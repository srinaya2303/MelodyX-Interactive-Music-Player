import java.awt.BorderLayout;
import java.awt.Button;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Label;
import java.awt.List;
import java.awt.Menu;
import java.awt.MenuBar;
import java.awt.MenuItem;
import java.awt.MenuShortcut;
import java.awt.Panel;
import java.awt.Scrollbar;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Random;
import java.util.Timer;
import java.util.TimerTask;

/**
 * MelodyX – Interactive Desktop Music Player
 * Tech Stack: Java, JLayer (MP3), Java Sound (WAV), AWT
 */
public class MelodyXPlayer extends Frame implements AudioEngine.PlaybackListener {
    private enum RepeatMode {
        OFF, ALL, ONE
    }

    private static final Color BG_DARK = new Color(18, 18, 28);
    private static final Color BG_PANEL = new Color(24, 24, 38);
    private static final Color BG_DOCK = new Color(22, 22, 34);
    private static final Color BTN_PRIMARY = new Color(124, 92, 255);
    private static final Color BTN_SECONDARY = new Color(42, 42, 64);
    private static final Color BTN_ACTIVE = new Color(0, 172, 140);
    private static final Color TEXT_PRIMARY = new Color(242, 242, 250);
    private static final Color TEXT_MUTED = new Color(156, 158, 184);

    private final AudioEngine audioEngine = new AudioEngine();
    private final java.util.List<Track> playlist = new ArrayList<>();
    private final Random random = new Random();

    private int currentIndex = -1;
    private boolean shuffle = false;
    private RepeatMode repeatMode = RepeatMode.ALL;

    private VisualizerCanvas visualizer;
    private ProgressCanvas progressBar;
    private List playlistBox;
    private Label statusLabel;
    private Label trackCountLabel;
    private Label volumeLabel;

    private Button playPauseBtn;
    private Button shuffleBtn;
    private Button repeatBtn;
    private Button muteBtn;
    private Scrollbar volumeBar;
    private Timer uiTimer;

    public MelodyXPlayer() {
        super("MelodyX – Interactive Music Player");
        audioEngine.setListener(this);

        buildMenuBar();
        buildUI();
        wireEvents();
        loadDefaultSongsFolder();
        startUiTimer();

        setSize(860, 560);
        setMinimumSize(new Dimension(760, 480));
        setLocationRelativeTo(null);
        setBackground(BG_DARK);
        setVisible(true);
    }

    private void buildMenuBar() {
        MenuBar mb = new MenuBar();

        Menu fileMenu = new Menu("File");
        MenuItem openItem = new MenuItem("Open Audio File...", new MenuShortcut(KeyEvent.VK_O));
        MenuItem openFolderItem = new MenuItem("Load Folder...");
        MenuItem exitItem = new MenuItem("Exit", new MenuShortcut(KeyEvent.VK_Q));
        openItem.addActionListener(e -> addFilesDialog());
        openFolderItem.addActionListener(e -> addFolderDialog());
        exitItem.addActionListener(e -> shutdownAndExit());
        fileMenu.add(openItem);
        fileMenu.add(openFolderItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        Menu playbackMenu = new Menu("Playback");
        MenuItem playItem = new MenuItem("Play / Pause", new MenuShortcut(KeyEvent.VK_P));
        MenuItem stopItem = new MenuItem("Stop");
        MenuItem nextItem = new MenuItem("Next Track", new MenuShortcut(KeyEvent.VK_RIGHT));
        MenuItem prevItem = new MenuItem("Previous Track", new MenuShortcut(KeyEvent.VK_LEFT));
        playItem.addActionListener(e -> handlePlayPause());
        stopItem.addActionListener(e -> handleStop());
        nextItem.addActionListener(e -> handleNext());
        prevItem.addActionListener(e -> handlePrevious());
        playbackMenu.add(playItem);
        playbackMenu.add(stopItem);
        playbackMenu.addSeparator();
        playbackMenu.add(nextItem);
        playbackMenu.add(prevItem);

        Menu helpMenu = new Menu("Help");
        MenuItem aboutItem = new MenuItem("About MelodyX");
        aboutItem.addActionListener(e -> showAboutDialog());
        helpMenu.add(aboutItem);

        mb.add(fileMenu);
        mb.add(playbackMenu);
        mb.add(helpMenu);
        setMenuBar(mb);
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 0));

        // Header bar
        Panel header = new Panel(new BorderLayout());
        header.setBackground(BG_DOCK);
        Panel brandPanel = new Panel(new FlowLayout(FlowLayout.LEFT, 16, 10));
        brandPanel.setBackground(BG_DOCK);
        Label titleLabel = new Label("MelodyX");
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        titleLabel.setForeground(TEXT_PRIMARY);
        Label tagLabel = new Label("Interactive Music Player  •  Java + JLayer + AWT");
        tagLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        tagLabel.setForeground(TEXT_MUTED);
        brandPanel.add(titleLabel);
        brandPanel.add(tagLabel);

        Panel statusPanel = new Panel(new FlowLayout(FlowLayout.RIGHT, 16, 14));
        statusPanel.setBackground(BG_DOCK);
        statusLabel = new Label("Ready");
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        statusLabel.setForeground(new Color(0, 212, 170));
        statusPanel.add(statusLabel);

        header.add(brandPanel, BorderLayout.WEST);
        header.add(statusPanel, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Center area: Visualizer (left) + Playlist (right)
        Panel center = new Panel(new BorderLayout(10, 0));
        center.setBackground(BG_DARK);

        visualizer = new VisualizerCanvas();
        center.add(visualizer, BorderLayout.CENTER);

        Panel playlistPanel = new Panel(new BorderLayout(0, 8));
        playlistPanel.setBackground(BG_PANEL);
        playlistPanel.setPreferredSize(new Dimension(280, 320));

        Panel plHeader = new Panel(new BorderLayout());
        plHeader.setBackground(BG_PANEL);
        Label plTitle = new Label("  PLAYLIST");
        plTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
        plTitle.setForeground(TEXT_PRIMARY);
        trackCountLabel = new Label("0 tracks  ");
        trackCountLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        trackCountLabel.setForeground(TEXT_MUTED);
        plHeader.add(plTitle, BorderLayout.WEST);
        plHeader.add(trackCountLabel, BorderLayout.EAST);
        playlistPanel.add(plHeader, BorderLayout.NORTH);

        playlistBox = new List(14, false);
        playlistBox.setBackground(new Color(30, 30, 46));
        playlistBox.setForeground(TEXT_PRIMARY);
        playlistBox.setFont(new Font("SansSerif", Font.PLAIN, 12));
        playlistPanel.add(playlistBox, BorderLayout.CENTER);

        Panel plButtons = new Panel(new FlowLayout(FlowLayout.CENTER, 6, 8));
        plButtons.setBackground(BG_PANEL);
        Button addFileBtn = createButton("+ Add", BTN_PRIMARY, TEXT_PRIMARY);
        Button addFolderBtn = createButton("Folder", BTN_SECONDARY, TEXT_PRIMARY);
        Button removeBtn = createButton("Remove", BTN_SECONDARY, TEXT_PRIMARY);
        Button clearBtn = createButton("Clear", BTN_SECONDARY, TEXT_MUTED);

        addFileBtn.addActionListener(e -> addFilesDialog());
        addFolderBtn.addActionListener(e -> addFolderDialog());
        removeBtn.addActionListener(e -> removeSelectedTrack());
        clearBtn.addActionListener(e -> clearPlaylist());

        plButtons.add(addFileBtn);
        plButtons.add(addFolderBtn);
        plButtons.add(removeBtn);
        plButtons.add(clearBtn);
        playlistPanel.add(plButtons, BorderLayout.SOUTH);

        center.add(playlistPanel, BorderLayout.EAST);
        add(center, BorderLayout.CENTER);

        // Bottom control dock
        Panel dock = new Panel(new GridBagLayout());
        dock.setBackground(BG_DOCK);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(6, 10, 2, 10);

        progressBar = new ProgressCanvas();
        dock.add(progressBar, gbc);

        gbc.gridy = 1;
        gbc.insets = new Insets(4, 14, 12, 14);
        Panel controlsRow = new Panel(new BorderLayout());
        controlsRow.setBackground(BG_DOCK);

        // Left: Shuffle / Repeat
        Panel leftControls = new Panel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        leftControls.setBackground(BG_DOCK);
        shuffleBtn = createButton("SHF: OFF", BTN_SECONDARY, TEXT_MUTED);
        repeatBtn = createButton("RPT: ALL", BTN_ACTIVE, TEXT_PRIMARY);
        leftControls.add(shuffleBtn);
        leftControls.add(repeatBtn);

        // Center: Prev / Play-Pause / Stop / Next
        Panel centerControls = new Panel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        centerControls.setBackground(BG_DOCK);
        Button prevBtn = createButton("<< Prev", BTN_SECONDARY, TEXT_PRIMARY);
        playPauseBtn = createButton("  Play  ", BTN_PRIMARY, TEXT_PRIMARY);
        playPauseBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
        Button stopBtn = createButton("Stop", BTN_SECONDARY, TEXT_PRIMARY);
        Button nextBtn = createButton("Next >>", BTN_SECONDARY, TEXT_PRIMARY);

        prevBtn.addActionListener(e -> handlePrevious());
        playPauseBtn.addActionListener(e -> handlePlayPause());
        stopBtn.addActionListener(e -> handleStop());
        nextBtn.addActionListener(e -> handleNext());

        centerControls.add(prevBtn);
        centerControls.add(playPauseBtn);
        centerControls.add(stopBtn);
        centerControls.add(nextBtn);

        // Right: Volume control
        Panel rightControls = new Panel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        rightControls.setBackground(BG_DOCK);
        muteBtn = createButton("Vol", BTN_SECONDARY, TEXT_PRIMARY);
        volumeBar = new Scrollbar(Scrollbar.HORIZONTAL, 80, 10, 0, 110);
        volumeBar.setPreferredSize(new Dimension(110, 16));
        volumeLabel = new Label("80%");
        volumeLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        volumeLabel.setForeground(TEXT_MUTED);
        rightControls.add(muteBtn);
        rightControls.add(volumeBar);
        rightControls.add(volumeLabel);

        controlsRow.add(leftControls, BorderLayout.WEST);
        controlsRow.add(centerControls, BorderLayout.CENTER);
        controlsRow.add(rightControls, BorderLayout.EAST);
        dock.add(controlsRow, gbc);

        add(dock, BorderLayout.SOUTH);
    }

    private Button createButton(String text, Color bg, Color fg) {
        Button btn = new Button(text);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFont(new Font("SansSerif", Font.BOLD, 11));
        return btn;
    }

    private void wireEvents() {
        playlistBox.addActionListener(e -> {
            int idx = playlistBox.getSelectedIndex();
            if (idx >= 0 && idx < playlist.size()) {
                playTrackAt(idx);
            }
        });

        progressBar.setSeekListener(fraction -> audioEngine.seekFraction(fraction));

        shuffleBtn.addActionListener(e -> {
            shuffle = !shuffle;
            shuffleBtn.setLabel(shuffle ? "SHF: ON" : "SHF: OFF");
            shuffleBtn.setBackground(shuffle ? BTN_ACTIVE : BTN_SECONDARY);
            shuffleBtn.setForeground(shuffle ? TEXT_PRIMARY : TEXT_MUTED);
        });

        repeatBtn.addActionListener(e -> {
            if (repeatMode == RepeatMode.OFF) {
                repeatMode = RepeatMode.ALL;
            } else if (repeatMode == RepeatMode.ALL) {
                repeatMode = RepeatMode.ONE;
            } else {
                repeatMode = RepeatMode.OFF;
            }
            repeatBtn.setLabel("RPT: " + repeatMode.name());
            repeatBtn.setBackground(repeatMode == RepeatMode.OFF ? BTN_SECONDARY : BTN_ACTIVE);
            repeatBtn.setForeground(repeatMode == RepeatMode.OFF ? TEXT_MUTED : TEXT_PRIMARY);
        });

        muteBtn.addActionListener(e -> {
            boolean nextMute = !audioEngine.isMuted();
            audioEngine.setMuted(nextMute);
            muteBtn.setLabel(nextMute ? "Mute" : "Vol");
            muteBtn.setBackground(nextMute ? new Color(190, 68, 82) : BTN_SECONDARY);
            volumeLabel.setText(nextMute ? "0%" : Math.round(audioEngine.getVolume() * 100) + "%");
        });

        volumeBar.addAdjustmentListener(e -> {
            int val = volumeBar.getValue();
            audioEngine.setVolume(val / 100f);
            muteBtn.setLabel(val == 0 ? "Mute" : "Vol");
            muteBtn.setBackground(val == 0 ? new Color(190, 68, 82) : BTN_SECONDARY);
            volumeLabel.setText(val + "%");
        });

        KeyAdapter keys = new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_SPACE -> handlePlayPause();
                    case KeyEvent.VK_S -> handleStop();
                    case KeyEvent.VK_N -> handleNext();
                    case KeyEvent.VK_P -> handlePrevious();
                    default -> { }
                }
            }
        };
        addKeyListener(keys);
        playlistBox.addKeyListener(keys);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdownAndExit();
            }
        });
    }

    private void startUiTimer() {
        uiTimer = new Timer("MelodyX-UI-Timer", true);
        uiTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                EventQueue.invokeLater(() -> {
                    visualizer.updateState(audioEngine.getCurrentTrack(), audioEngine.getState());
                    progressBar.updateProgress(
                            audioEngine.getPositionMillis(),
                            audioEngine.getDurationMillis(),
                            audioEngine.getProgressFraction()
                    );
                });
            }
        }, 100, 65);
    }

    private void loadDefaultSongsFolder() {
        File songsDir = new File("songs");
        if (songsDir.exists() && songsDir.isDirectory()) {
            addSongsFromDirectory(songsDir);
        }
        if (!playlist.isEmpty()) {
            currentIndex = 0;
            playlistBox.select(0);
            visualizer.updateState(playlist.get(0), AudioEngine.State.STOPPED);
            setStatus("Loaded " + playlist.size() + " track(s) from songs/");
        }
    }

    private void addFilesDialog() {
        FileDialog fd = new FileDialog(this, "Select MP3 or WAV Audio File", FileDialog.LOAD);
        fd.setFile("*.mp3;*.wav");
        fd.setVisible(true);
        String fileName = fd.getFile();
        String dir = fd.getDirectory();
        if (fileName != null && dir != null) {
            File file = new File(dir, fileName);
            if (isSupportedAudio(file)) {
                addTrack(file);
                if (playlist.size() == 1 || audioEngine.getState() == AudioEngine.State.STOPPED) {
                    currentIndex = playlist.size() - 1;
                    playlistBox.select(currentIndex);
                    playTrackAt(currentIndex);
                }
            } else {
                setStatus("Unsupported file. Choose .mp3 or .wav");
            }
        }
    }

    private void addFolderDialog() {
        FileDialog fd = new FileDialog(this, "Select Any Audio File Inside Target Folder", FileDialog.LOAD);
        fd.setVisible(true);
        String dir = fd.getDirectory();
        if (dir != null) {
            int added = addSongsFromDirectory(new File(dir));
            setStatus("Added " + added + " track(s) from folder");
        }
    }

    private int addSongsFromDirectory(File dir) {
        File[] files = dir.listFiles();
        if (files == null) {
            return 0;
        }
        int added = 0;
        for (File file : files) {
            if (file.isFile() && isSupportedAudio(file)) {
                if (addTrack(file)) {
                    added++;
                }
            }
        }
        return added;
    }

    private boolean isSupportedAudio(File file) {
        String lower = file.getName().toLowerCase();
        return lower.endsWith(".mp3") || lower.endsWith(".wav");
    }

    private boolean addTrack(File file) {
        for (Track existing : playlist) {
            if (existing.getFile().getAbsolutePath().equalsIgnoreCase(file.getAbsolutePath())) {
                return false;
            }
        }
        Track track = new Track(file);
        playlist.add(track);
        playlistBox.add(track.toString());
        updateTrackCount();
        return true;
    }

    private void removeSelectedTrack() {
        int idx = playlistBox.getSelectedIndex();
        if (idx < 0 || idx >= playlist.size()) {
            return;
        }
        if (idx == currentIndex) {
            audioEngine.stop();
        }
        playlist.remove(idx);
        playlistBox.remove(idx);
        if (currentIndex >= playlist.size()) {
            currentIndex = playlist.size() - 1;
        }
        updateTrackCount();
        setStatus("Removed track");
    }

    private void clearPlaylist() {
        audioEngine.stop();
        playlist.clear();
        playlistBox.removeAll();
        currentIndex = -1;
        updateTrackCount();
        visualizer.updateState(null, AudioEngine.State.STOPPED);
        setStatus("Playlist cleared");
    }

    private void updateTrackCount() {
        trackCountLabel.setText(playlist.size() + (playlist.size() == 1 ? " track  " : " tracks  "));
    }

    private void handlePlayPause() {
        if (playlist.isEmpty()) {
            addFilesDialog();
            return;
        }
        AudioEngine.State state = audioEngine.getState();
        if (state == AudioEngine.State.PLAYING || state == AudioEngine.State.PAUSED) {
            audioEngine.togglePause();
        } else {
            int selected = playlistBox.getSelectedIndex();
            int target = selected >= 0 ? selected : Math.max(0, currentIndex);
            playTrackAt(target);
        }
    }

    private void handleStop() {
        audioEngine.stop();
        setStatus("Stopped");
    }

    private void handleNext() {
        if (playlist.isEmpty()) {
            return;
        }
        int nextIdx;
        if (shuffle && playlist.size() > 1) {
            do {
                nextIdx = random.nextInt(playlist.size());
            } while (nextIdx == currentIndex);
        } else {
            nextIdx = currentIndex + 1;
            if (nextIdx >= playlist.size()) {
                nextIdx = 0;
            }
        }
        playTrackAt(nextIdx);
    }

    private void handlePrevious() {
        if (playlist.isEmpty()) {
            return;
        }
        int prevIdx = currentIndex - 1;
        if (prevIdx < 0) {
            prevIdx = playlist.size() - 1;
        }
        playTrackAt(prevIdx);
    }

    private void playTrackAt(int index) {
        if (index < 0 || index >= playlist.size()) {
            return;
        }
        currentIndex = index;
        playlistBox.select(index);
        Track track = playlist.get(index);
        audioEngine.play(track);
    }

    private void setStatus(String text) {
        EventQueue.invokeLater(() -> statusLabel.setText(text));
    }

    private void showAboutDialog() {
        Dialog dlg = new Dialog(this, "About MelodyX", true);
        dlg.setLayout(new BorderLayout(10, 10));
        dlg.setBackground(BG_PANEL);

        Label info = new Label("MelodyX – Interactive Music Player  |  Java, JLayer & AWT", Label.CENTER);
        info.setForeground(TEXT_PRIMARY);
        info.setFont(new Font("SansSerif", Font.BOLD, 12));
        Label note = new Label("Supports MP3 (JLayer) and WAV (Java Sound) playback.", Label.CENTER);
        note.setForeground(TEXT_MUTED);
        Button ok = createButton("Close", BTN_PRIMARY, TEXT_PRIMARY);
        ok.addActionListener(e -> dlg.dispose());

        Panel center = new Panel(new BorderLayout(4, 6));
        center.setBackground(BG_PANEL);
        center.add(info, BorderLayout.NORTH);
        center.add(note, BorderLayout.CENTER);
        dlg.add(center, BorderLayout.CENTER);
        Panel south = new Panel(new FlowLayout(FlowLayout.CENTER));
        south.setBackground(BG_PANEL);
        south.add(ok);
        dlg.add(south, BorderLayout.SOUTH);

        dlg.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                dlg.dispose();
            }
        });
        dlg.setSize(400, 140);
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    private void shutdownAndExit() {
        if (uiTimer != null) {
            uiTimer.cancel();
        }
        audioEngine.stop();
        dispose();
        System.exit(0);
    }

    @Override
    public void onStateChanged(AudioEngine.State newState, Track track) {
        EventQueue.invokeLater(() -> {
            if (newState == AudioEngine.State.PLAYING) {
                playPauseBtn.setLabel("  Pause  ");
                statusLabel.setText("Playing: " + (track != null ? track.getTitle() : ""));
            } else if (newState == AudioEngine.State.PAUSED) {
                playPauseBtn.setLabel(" Resume ");
                statusLabel.setText("Paused: " + (track != null ? track.getTitle() : ""));
            } else {
                playPauseBtn.setLabel("  Play  ");
                statusLabel.setText("Ready");
            }
        });
    }

    @Override
    public void onTrackFinished(Track track) {
        EventQueue.invokeLater(() -> {
            if (repeatMode == RepeatMode.ONE) {
                playTrackAt(currentIndex);
            } else if (repeatMode == RepeatMode.ALL) {
                handleNext();
            } else if (currentIndex + 1 < playlist.size()) {
                handleNext();
            } else {
                setStatus("Playback finished");
            }
        });
    }

    @Override
    public void onError(String message) {
        setStatus("Error: " + message);
    }

    public static void main(String[] args) {
        EventQueue.invokeLater(MelodyXPlayer::new);
    }
}
