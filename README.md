# MelodyX – Interactive Music Player

An interactive desktop music player built with **Java**, **JLayer** (MP3 playback), **Java Sound API** (WAV playback), and **AWT** with a modern dark-themed interface.

## Features
- **Playback Controls:** Play, Pause, Resume, Stop, Previous, Next
- **Modes:** Shuffle (`SHF`) and Repeat (`OFF` / `ALL` / `ONE`)
- **Dual Audio Engine:**
  - `.mp3` playback using **JLayer** (`lib/jlayer-1.0.1.jar`)
  - `.wav` playback using **Java Sound API** (`javax.sound.sampled.Clip`)
- **Custom AWT Visualizer:** Rotating vinyl disc animation, track info, format badge, status pill, and live animated equalizer bars
- **Interactive Seek Bar:** Click anywhere on the progress bar to seek, with `MM:SS` elapsed and total time display
- **Playlist Management:** Auto-loads tracks from `songs/`, plus `+ Add`, `Folder`, `Remove`, and `Clear` controls
- **Volume & Mute Control:** Horizontal volume scrollbar with mute toggle (full live gain control on WAV)
- **Keyboard Shortcuts:**
  - `Space` — Play / Pause
  - `S` — Stop
  - `N` — Next Track
  - `P` — Previous Track

## Tech Stack
- **Java** (OpenJDK 25.0.2)
- **JLayer 1.0.1** (`javazoom.jl.player.Player`)
- **Java AWT** (`Frame`, `Canvas`, `Panel`, `List`, `Button`, `MenuBar`, `FileDialog`, `Scrollbar`)

## Project Structure
```text
Music/
├── lib/
│   └── jlayer-1.0.1.jar         # JLayer MP3 decoder/player library
├── songs/
│   ├── MelodyX_Demo_Sunrise.wav # Sample demo track 1
│   └── MelodyX_Demo_Midnight.wav# Sample demo track 2
├── src/
│   ├── MelodyXPlayer.java       # Main AWT desktop window & UI controller
│   ├── AudioEngine.java         # MP3 (JLayer) & WAV (Java Sound) playback engine
│   ├── VisualizerCanvas.java    # Double-buffered vinyl & equalizer AWT canvas
│   ├── ProgressCanvas.java      # Interactive seek/progress bar AWT canvas
│   ├── Track.java               # Track metadata model
│   └── SampleTrackGenerator.java# Utility that generated the demo WAV tracks
├── out/                         # Compiled .class files
├── build.bat                    # One-click compile script
├── run.bat                      # One-click launch script
└── README.md
```

## How to Run
1. Double-click **`run.bat`** (or run `run.bat` from Command Prompt).
   - It automatically builds the project if needed and launches **MelodyX**.
2. Drop any `.mp3` or `.wav` files into the `songs/` folder to have them load automatically, or click **`+ Add`** in the player.
