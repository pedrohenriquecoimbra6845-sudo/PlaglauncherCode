//! Processo paralelo persistente para tarefas independentes do rasterizador PetLib.
//!
//! O pool vive durante a vida do processo nativo. A thread chamadora também
//! executa tarefas, portanto a fila continua progredindo mesmo quando o pool
//! auxiliar está desativado ou nenhum worker pôde ser criado.

use std::collections::VecDeque;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Condvar, Mutex, MutexGuard, OnceLock};

/// Corpo da tarefa. O argumento é válido até run_jobs aguardar a conclusão.
type Run = unsafe fn(*mut ());

#[derive(Clone, Copy)]
pub(crate) struct Job {
    pub(crate) run: Run,
    pub(crate) arg: *mut (),
}

// SAFETY: run_jobs mantém os dados referenciados vivos até pending chegar a zero.
unsafe impl Send for Job {}

struct PoolState {
    queue: VecDeque<Job>,
    pending: usize,
    panicked: bool,
    enabled: bool,
}

struct Shared {
    /// Serializes batches so pending/panicked state always belongs to one caller.
    batch: Mutex<()>,
    state: Mutex<PoolState>,
    job_ready: Condvar,
    all_done: Condvar,
}

static POOL: OnceLock<Arc<Shared>> = OnceLock::new();
static WORKERS_ENABLED: AtomicBool = AtomicBool::new(true);

fn lock_state(shared: &Shared) -> MutexGuard<'_, PoolState> {
    // Recupera o estado após poison em vez de derrubar as threads restantes.
    shared.state.lock().unwrap_or_else(|poisoned| poisoned.into_inner())
}

/// Liga/desliga os workers auxiliares. Desligado, a thread chamadora executa
/// a fila sequencialmente; tarefas em andamento terminam normalmente.
pub(crate) fn set_enabled(enabled: bool) {
    WORKERS_ENABLED.store(enabled, Ordering::Release);
    if let Some(shared) = POOL.get() {
        lock_state(shared).enabled = enabled;
        // Ao ligar, acorda todos os workers que estavam aguardando.
        shared.job_ready.notify_all();
    }
}

/// Retorna se o processamento auxiliar está habilitado.
pub(crate) fn is_enabled() -> bool {
    WORKERS_ENABLED.load(Ordering::Acquire)
}

/// Executa uma leva de tarefas independentes e aguarda todas terminarem.
/// `workers` é o número máximo de threads auxiliares e só é usado na
/// primeira inicialização; a thread chamadora sempre participa do trabalho.
pub(crate) fn run_jobs(jobs: &[Job], workers: usize) {
    if jobs.is_empty() {
        return;
    }
    let shared = POOL.get_or_init(|| spawn(workers));
    // A single batch owns the shared pending counter and panic result at a time.
    let _batch = shared.batch.lock().unwrap_or_else(|poisoned| poisoned.into_inner());
    {
        let mut state = lock_state(shared);
        state.enabled = WORKERS_ENABLED.load(Ordering::Acquire);
        state.panicked = false;
        state.queue.extend(jobs.iter().copied());
        state.pending += jobs.len();
        if state.enabled {
            shared.job_ready.notify_all();
        }
    }

    // A thread chamadora ajuda a executar tarefas. Isso evita deadlock e
    // garante progresso mesmo se a criação de algum worker falhar.
    loop {
        let job = {
            let mut state = lock_state(shared);
            loop {
                if let Some(job) = state.queue.pop_front() {
                    break Some(job);
                }
                if state.pending == 0 {
                    break None;
                }
                state = shared
                    .all_done
                    .wait(state)
                    .unwrap_or_else(|poisoned| poisoned.into_inner());
            }
        };
        match job {
            Some(job) => execute(shared, job),
            None => break,
        }
    }

    if lock_state(shared).panicked {
        panic!("parallel PetLib task panicked");
    }
}

fn execute(shared: &Shared, job: Job) {
    // SAFETY: run/arg foram construídos pelo chamador e permanecem válidos
    // até a contagem pending chegar a zero.
    let ok = catch_unwind(AssertUnwindSafe(|| unsafe { (job.run)(job.arg) })).is_ok();
    let mut state = lock_state(shared);
    state.pending = state.pending.saturating_sub(1);
    if !ok {
        state.panicked = true;
    }
    if state.pending == 0 {
        shared.all_done.notify_all();
    }
}

fn worker_loop(shared: Arc<Shared>) {
    loop {
        let job = {
            let mut state = lock_state(&shared);
            loop {
                if state.enabled {
                    if let Some(job) = state.queue.pop_front() {
                        break job;
                    }
                }
                state = shared
                    .job_ready
                    .wait(state)
                    .unwrap_or_else(|poisoned| poisoned.into_inner());
            }
        };
        execute(&shared, job);
    }
}

fn spawn(workers: usize) -> Arc<Shared> {
    let shared = Arc::new(Shared {
        batch: Mutex::new(()),
        state: Mutex::new(PoolState {
            queue: VecDeque::new(),
            pending: 0,
            panicked: false,
            enabled: WORKERS_ENABLED.load(Ordering::Acquire),
        }),
        job_ready: Condvar::new(),
        all_done: Condvar::new(),
    });

    for index in 0..workers {
        let worker_shared = Arc::clone(&shared);
        // Falha ao criar um worker não encerra o app: a thread chamadora
        // continua consumindo toda a fila.
        let _ = std::thread::Builder::new()
            .name(format!("PetLibWorker{index}"))
            .spawn(move || worker_loop(worker_shared));
    }
    shared
}
