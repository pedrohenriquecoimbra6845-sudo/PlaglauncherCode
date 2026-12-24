use std::sync::mpsc;
use std::thread;

pub struct WorkerPool {
    sender: mpsc::Sender<Box<dyn FnOnce() + Send + 'static>>,
}

impl WorkerPool {
    // Cria N threads paralelas de acordo com os núcleos do processador
    pub fn new(num_threads: usize) -> Self {
        let (sender, receiver) = mpsc::channel::<Box<dyn FnOnce() + Send + 'static>>();
        let receiver = std::sync::Arc::new(std::sync::Mutex::new(receiver));

        for _ in 0..num_threads {
            let rx = std::sync::Arc::clone(&receiver);
            thread::spawn(move || loop {
                // Pega a próxima tarefa da fila e executa imediatamente
                let task = {
                    let lock = rx.lock().unwrap();
                    lock.recv()
                };

                match task {
                    Ok(job) => job(),
                    Err(_) => break, // Encerra a thread quando o canal fecha
                }
            });
        }

        Self { sender }
    }

    // Envia uma tarefa pesada para rodar em paralelo sem travar o jogo
    pub fn execute<F>(&self, f: F)
    where
        F: FnOnce() + Send + 'static,
    {
        let _ = self.sender.send(Box::new(f));
    }
}

#[cfg(test)]
mod tests {
    use super::WorkerPool;
    use std::sync::atomic::{AtomicUsize, Ordering};
    use std::sync::{mpsc, Arc};
    use std::time::Duration;

    #[test]
    fn runs_every_task_on_the_pool() {
        let pool = WorkerPool::new(4);
        let done = Arc::new(AtomicUsize::new(0));
        let (tx, rx) = mpsc::channel();
        for _ in 0..32 {
            let done = Arc::clone(&done);
            let tx = tx.clone();
            pool.execute(move || {
                done.fetch_add(1, Ordering::SeqCst);
                let _ = tx.send(());
            });
        }
        for _ in 0..32 {
            rx.recv_timeout(Duration::from_secs(5)).expect("a task did not finish");
        }
        assert_eq!(done.load(Ordering::SeqCst), 32);
    }
}
