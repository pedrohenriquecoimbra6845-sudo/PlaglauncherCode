//! Plag Launcher: Minecraft Rust Edition starts straight into the game from what Plag wrote,
//! and the installation of the game files is driven by Plag's own screen. The engine's own
//! launcher screen is never shown. This file is added to the engine source by
//! `rust-engine/patch_engine.py` when the "Rust Engine" workflow builds it.
use jni::{
    JNIEnv,
    objects::{JClass, JString},
    sys::{jboolean, jstring},
};
use serde::Deserialize;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU8, AtomicU64, Ordering};
use winit::application::ApplicationHandler;

static STAGE: AtomicU8 = AtomicU8::new(0);
static DONE: AtomicU64 = AtomicU64::new(0);
static TOTAL: AtomicU64 = AtomicU64::new(0);

/// What Plag leaves in `plag-launch.json` right before it opens the game.
#[derive(Default, Deserialize)]
#[serde(default)]
struct Request {
    /// Offline player name (used when there is no session).
    name: String,
    /// Session file written by Plag for a Microsoft or Ely.by account (the game reads it once and deletes it).
    session: Option<String>,
    /// Server to join right away, if any.
    server: String,
}

/// The game never opens the engine's launcher: it needs the request written by Plag.
pub(crate) fn start(home: &Path) -> Option<horizon_client::Result<Box<dyn ApplicationHandler>>> {
    Some(play(home))
}

fn play(home: &Path) -> horizon_client::Result<Box<dyn ApplicationHandler>> {
    let file = home.join("plag-launch.json");
    let bytes = std::fs::read(&file).map_err(|_| "Abra o Minecraft Rust Edition pelo Plag.")?;
    let _ = std::fs::remove_file(&file);
    let request: Request = serde_json::from_slice(&bytes)?;
    let home_buf: PathBuf = home.to_path_buf();
    if !horizon_client::official_install::ready(&home_buf) {
        return Err("O Minecraft Rust ainda nao foi baixado. Baixe no Plag e tente de novo.".into());
    }
    // The same preparation the engine's own launcher did before it opened the game, so that every
    // setting chosen in Plag takes effect (resolution, interface size, screen, touch controls...).
    horizon_client::android_runtime::graphics_startup::configure(home_buf.clone());
    let mut config = crate::catalog::Config::load(&home_buf);
    if horizon_client::android_runtime::graphics_startup::recover(&home_buf) {
        config.renderer = crate::catalog::RendererMode::VulkanCompatibility;
        let _ = config.save(&home_buf);
    }
    horizon_client::android_runtime::configure_worker_limit(config.worker_limit);
    horizon_client::android_runtime::configure_cache_budget(config.cache_budget_mib);
    crate::configure_input_mode(config.input_host);
    crate::device_runtime::configure(config.device);
    crate::platform::set_orientation(config.orientation);
    crate::native_ime::configure_screen(config.screen.immersive, config.screen.avoid_cutout);
    winit::platform::android::set_native_content_aspect(config.screen.aspect.ratio());
    horizon_client::ui_theme::set_android_dpi(crate::platform::display_density());
    horizon_client::ui_theme::set_ui_scale_percent(config.ui_scale_percent);
    crate::display::set_scale(config.render_scale);
    horizon_client::android_resources::repair_structure_transforms(
        &home.join("engine-data.zip"),
        &home
            .join(".local/horizon-client")
            .join(horizon_core::VANILLA_VERSION),
    )?;
    config.apply_experimental_to_game(&home_buf);
    let game_home = config.game_home(&home_buf);
    std::fs::create_dir_all(&game_home)?;
    // First run: the touch controls need their storage and the factory layout.
    horizon_client::touch::Settings::ensure_system_storage(
        &game_home,
        horizon_client::touch::ControlStyle::Mcpe,
    );
    horizon_client::touch::Settings::ensure_system_storage(
        &game_home,
        horizon_client::touch::ControlStyle::GoyControl,
    );
    let touch_file = game_home.join("horizon-touch.json");
    if !touch_file.exists() {
        let touch = horizon_client::touch::Settings::default_mcpe();
        let _ = touch.save_to(&touch_file);
    }
    let session_file = request
        .session
        .as_deref()
        .map(PathBuf::from)
        .filter(|path| path.is_file());
    let wanted = if request.name.trim().is_empty() {
        config.name.as_str()
    } else {
        request.name.as_str()
    };
    let name = crate::catalog::truncate_player_name(wanted);
    horizon_client::android_runtime::clear_gamepads();
    // Plag talks to the running game through this local channel (options changed live from Plag's menu).
    let control = home.join("control.json");
    let _ = std::fs::remove_file(&control);
    let launch = crate::game_launch::LaunchRequest {
        resources: home
            .join(".local/horizon-client")
            .join(horizon_core::VANILLA_VERSION),
        game_home,
        session_file,
        offline_name: if name.is_empty() { "Player".into() } else { name },
        server: request.server,
        control_socket: Some(control),
        extra_arguments: Vec::new(),
        open_gl: config.renderer == crate::catalog::RendererMode::OpenGl,
        gpu_batching: config.renderer == crate::catalog::RendererMode::Vulkan,
    };
    crate::document_store::set_game_active(true);
    match crate::game_launch::start(launch) {
        Ok(game) => Ok(game),
        Err(error) => {
            crate::document_store::set_game_active(false);
            Err(error)
        }
    }
}

fn text(env: &mut JNIEnv<'_>, value: &JString<'_>) -> Option<String> {
    env.get_string(value).ok().map(Into::into)
}

fn reply(env: &mut JNIEnv<'_>, value: &str) -> jstring {
    env.new_string(value)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

/// Are the game files (downloaded from Mojang and prepared) already on the phone?
#[unsafe(no_mangle)]
extern "system" fn Java_dev_horizon_android_PlagBridge_nativeReady(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    home: JString<'_>,
) -> jboolean {
    let Some(home) = text(&mut env, &home) else {
        return 0;
    };
    u8::from(horizon_client::official_install::ready(Path::new(&home)))
}

/// Downloads and prepares the game files; blocks until it ends. An empty answer means it worked.
#[unsafe(no_mangle)]
extern "system" fn Java_dev_horizon_android_PlagBridge_nativeInstall(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    home: JString<'_>,
    cache: JString<'_>,
) -> jstring {
    let (Some(home), Some(cache)) = (text(&mut env, &home), text(&mut env, &cache)) else {
        return reply(&mut env, "Caminho invalido.");
    };
    let outcome = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        horizon_client::official_install::configure_download_cache_dir(PathBuf::from(&cache));
        let home = PathBuf::from(&home);
        if !home.join("engine-data.zip").is_file() {
            return Err("O APK esta sem os dados do jogo.".to_string());
        }
        horizon_client::official_install::install_with_progress(&home, |update| {
            STAGE.store(update.stage as u8, Ordering::Relaxed);
            DONE.store(update.done, Ordering::Relaxed);
            TOTAL.store(update.total, Ordering::Relaxed);
        })
        .map_err(|e| e.to_string())
    }));
    let message = match outcome {
        Ok(Ok(())) => String::new(),
        Ok(Err(error)) => error,
        Err(_) => "A instalacao parou de repente.".to_string(),
    };
    reply(&mut env, &message)
}

/// "stage,done,total" of the installation in progress.
#[unsafe(no_mangle)]
extern "system" fn Java_dev_horizon_android_PlagBridge_nativeProgress(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    let line = format!(
        "{},{},{}",
        STAGE.load(Ordering::Relaxed),
        DONE.load(Ordering::Relaxed),
        TOTAL.load(Ordering::Relaxed)
    );
    reply(&mut env, &line)
}
