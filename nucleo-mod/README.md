# Plag Client (the "Nucleo" mod) / Plag Client (o mod "Núcleo")

A client-side Minecraft mod of the **Plag Launcher**. Everything works alone: nobody else needs the mod.

Um mod de Minecraft (só cliente) do **Plag Launcher**. Tudo funciona sozinho: ninguém mais precisa ter o mod.

## What it does / O que faz

| | English | Português |
| --- | --- | --- |
| Title screen panel | The Plag logo, the pictures of 22 launchers (10 for phones, 12 for PC) and a mark on the one in use. | O logo do Plag, as imagens de 22 launchers (10 de celular, 12 de PC) e uma marca no que está em uso. |
| Edition banner | The game says "JAVA EDITION" under its logo; with the mod it says **PLAG EDITION**, or the name of the launcher in use ("ZALITH 2 EDITION"). The official Minecraft Launcher keeps "JAVA EDITION". | O jogo escreve "JAVA EDITION" embaixo da logo; com o mod escreve **PLAG EDITION**, ou o nome do launcher em uso ("ZALITH 2 EDITION"). O Minecraft Launcher oficial mantém "JAVA EDITION". |
| Pictures beside names | In the tab list, in the chat and above the head: the picture of **your** launcher beside your nick, and the badge of the creators beside their nicks (for everybody who sees them). | Na lista de jogadores (Tab), no chat e em cima da cabeça: a imagem do **seu** launcher ao lado do seu nick, e o selo dos criadores ao lado dos nicks deles (para todo mundo que os vê). |
| Loading screen | The intro video of the Plag Launcher plays over the red Mojang screen, then a small bar until the game is ready. Fabric versions only. No sound (the game cannot play a video). | A intro em vídeo do Plag Launcher passa por cima da tela vermelha da Mojang, depois uma barrinha até o jogo ficar pronto. Só nas versões Fabric. Sem som (o jogo não toca vídeo). |

Creators / Criadores: `PedznbPK` = Plag Launcher owner / Dono do Plag Launcher, `Excambaw` = BawMC owner / Dono do
BawMC, `Dubizao` = content creator / Criador de Conteúdo. The list is in `common/java/.../NucleoBadges.java`.

The mod cannot know the launcher of **other** players (there is no message between players, on purpose), so only
your own launcher gets its picture beside your nick.

O mod não tem como saber o launcher dos **outros** jogadores (não existe mensagem entre jogadores, de propósito),
então só o seu launcher ganha a imagem ao lado do seu nick.

## The pictures of the launchers / As imagens dos launchers

Put one picture per launcher in `nucleo-mod/common/icons/<id>.png` (any size, ideally square with a transparent
background) and run `python3 nucleo-mod/tools/make_icons.py` (needs Pillow). It makes the sizes that the mod uses,
the font and the sheet for Minecraft 1.8.9. A launcher without a picture shows a small colored tag with letters
(made by the mod, **not** the official logo).

Coloque uma imagem por launcher em `nucleo-mod/common/icons/<id>.png` (qualquer tamanho, de preferência quadrada
com fundo transparente) e rode `python3 nucleo-mod/tools/make_icons.py` (precisa do Pillow). Ele faz os tamanhos
que o mod usa, a fonte e a folha do Minecraft 1.8.9. Launcher sem imagem mostra uma etiqueta colorida com letras
(feita pelo mod, **não** é o logo oficial).

| id | Launcher | id | Launcher |
| --- | --- | --- | --- |
| `amethyst` | Amethyst Launcher | `vanilla` | Minecraft Launcher |
| `cryogenic` | Cryogenic Launcher | `lunar` | Lunar Client |
| `plag` | Plag Launcher | `badlion` | Badlion Client |
| `cubic` | Cubic Launcher | `horizon` | Horizon Launcher |
| `amber` | Amber Launcher | `cmclient` | CM Client (1.8) |
| `thorium` | Thorium Launcher | `sklauncher` | SK Launcher |
| `mojo` | Mojo Launcher | `tlauncher` | TLauncher |
| `zalith1` | Zalith Launcher 1 | `oneclient` | OneClient |
| `zalith2` | Zalith Launcher 2 | `flick` | Flick Client |
| `fcl` | Fold Craft Launcher | `dawn` | Dawn Client |
| | | `curseforge` | CurseForge |
| | | `modrinth` | Modrinth App |

The badges of the creators (`badge_plag`, `badge_baw`, `badge_creator`) are drawn by `make_icons.py` itself.

The loading screen comes from the video in `common/intro/plag-intro.mp4`: `python3 nucleo-mod/tools/make_intro.py`
turns it into one picture sheet (needs ffmpeg and Pillow).

## How it finds the launcher / Como descobre o launcher

It is **not artificial intelligence**, only simple rules, and it can be wrong. It says how sure it is
("(likely)" / "(guess)" under the name).

Não é **inteligência artificial**, são só regras simples, e pode errar. Ele mostra o quanto tem certeza
("(provável)" / "(palpite)" embaixo do nome).

1. `-Dnucleo.launcher=plag` (or `tokito`, the old name): the Plag Launcher says its own name. Sure.
2. `-Dminecraft.launcher.brand`: the name every launcher is supposed to send to the game.
3. Folders: the launchers for phones keep the game inside their own app folder
   (`com.tokito.laucher`, `com.movtery.zalithlauncher`, `org.angelauramc.amethyst`, `com.tungsten.fcl`, ...);
   the ones for PC leave their name in the folders (`.tlauncher`, `ModrinthApp`, `.lunarclient`, ...).
4. Environment variables of the Pojav family (`POJAV_*`, `FCL_*`) only say "a launcher for phones".

Zalith 1 and Zalith 2 use the same app folder and name; the version of the launcher tells them apart, and without
it the guess is Zalith 2. Cryogenic, Cubic, Amber, Thorium, Horizon, CM Client, Flick and Dawn are found by their
name only, because their real package names are not known: please send the real ones if the detection misses.

## Folders / Pastas

| Folder | What |
| --- | --- |
| `common/java` | Shared code, plain Java 8, no game classes: the list of launchers, detection, panel, banner, loading screen, badges. |
| `common/resources` | The pictures that go into the jars (made by the scripts in `tools`). |
| `common/icons`, `common/intro` | The pictures and the video that the scripts use. |
| `common/test` | Tests that run without the game (and draw pictures of the panel, the banner and the loading screen). |
| `tools` | `make_icons.py` and `make_intro.py`. |
| `fabric-1.21.11` | Fabric, Minecraft 1.21.11 (needs Fabric API). |
| `fabric-26.2` | Fabric, Minecraft 26.2 (needs Fabric API). |
| `forge-1.8.9` | Forge, Minecraft 1.8.9 (the pictures beside names use the game's own unicode font page E0). |

Each version only writes a few small things (`NucleoPainter`: rectangle, text, picture) plus the parts that touch
the game (names, banner, loading screen). Everything else is the same code.

The parts that change the game (chat, name above the head) use Mixin with `require = 0`: if the game changes and a
hook no longer fits, that one feature is skipped instead of crashing the game. Each feature turns itself off, with a
line in the game log starting with `[Nucleo]`, if it throws an error.

## Build / Compilar

Everything is built by GitHub Actions (`.github/workflows/nucleo-mod.yml`). On the `plag` branch the jars are
published in the release `nucleo-latest`. Only the versions that really built are there. Nothing here was tested
inside the game: it is compiled, not played.

Tudo é compilado pelo GitHub Actions (`.github/workflows/nucleo-mod.yml`). Na branch `plag` os `.jar` vão para o
release `nucleo-latest`. Só as versões que realmente compilaram aparecem lá. Nada daqui foi testado dentro do
jogo: foi compilado, não jogado.

## Options / Opções

* `-Dnucleo.hide=true` turns everything off.
* `-Dnucleo.edition=false` keeps the game's own "JAVA EDITION" banner.
* `-Dnucleo.loading=false` keeps the red Mojang loading screen.
* `-Dnucleo.lang=pt` / `en` chooses the language (the launcher sends its own).
* `-Dnucleo.cullBiomes=true` (Fabric 1.21.11): turns the biome color blend off while you play (chunks are built faster); your value comes back when you leave the world. `-Dnucleo.cullCaves=true` (Fabric 1.21.11): underground in the Overworld (no sky light, below Y 56) entities are drawn at the shortest distance, and your value comes back on the surface. The Plag Launcher sends them from its Performance page. / Desliga a mistura de cor dos biomas (chunks mais rápidos) e, debaixo da terra no Overworld, desenha as entidades na menor distância.
* `-Dnucleo.preload=8` (Fabric 1.21.11 and 26.2): the "Loading terrain" screen stays open until the chunks around the player are loaded and built (no new chunk for a second and nothing left to build, at least 1.5 s, at most the given number of seconds, 30 at the most). Without it the mod does not wait. The Plag Launcher sends it with its "MobileGlues Fix" option.
