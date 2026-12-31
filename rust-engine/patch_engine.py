#!/usr/bin/env python3
"""Plag Launcher: make the Horizon Android engine (MIT) start straight into the game.

Usage: patch_engine.py <engine checkout>
Adds rust-engine/plag.rs as crates/horizon-client/src/android/plag.rs and makes android_main
use it instead of the engine's own launcher screen. Every edit must match exactly once.
"""
import pathlib
import shutil
import sys

engine = pathlib.Path(sys.argv[1])
here = pathlib.Path(__file__).resolve().parent
src = engine / "crates/horizon-client/src"
shutil.copyfile(here / "plag.rs", src / "android/plag.rs")

main = src / "android_main.rs"
text = main.read_text()


def edit(old, new):
    global text
    assert text.count(old) == 1, f"expected one match of: {old[:60]!r}"
    text = text.replace(old, new)


edit(
    '#[path = "android/platform.rs"]\nmod platform;\n',
    '#[path = "android/platform.rs"]\nmod platform;\n#[path = "android/plag.rs"]\nmod plag;\n',
)
edit(
    """    let mut launcher = launcher::Launcher::new(home.clone());
    let result = android_event_loop()
        .map_err(|e| -> Box<dyn std::error::Error> { e.into() })
        .and_then(|events| events.run_app(&mut launcher).map_err(Into::into));
""",
    """    // Plag Launcher: the game starts from what Plag wrote; the engine's own launcher screen is not shown.
    let mut launcher: Option<launcher::Launcher> = None;
    let result = match plag::start(&home) {
        Some(Ok(mut game)) => android_event_loop()
            .map_err(|e| -> Box<dyn std::error::Error> { e.into() })
            .and_then(|events| events.run_app(&mut game).map_err(Into::into)),
        Some(Err(error)) => Err(error),
        None => {
            let mut original = launcher::Launcher::new(home.clone());
            let outcome = android_event_loop()
                .map_err(|e| -> Box<dyn std::error::Error> { e.into() })
                .and_then(|events| events.run_app(&mut original).map_err(Into::into));
            launcher = Some(original);
            outcome
        }
    };
""",
)
main.write_text(text)
print("engine patched for Plag")
