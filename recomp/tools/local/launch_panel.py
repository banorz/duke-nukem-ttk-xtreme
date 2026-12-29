#!/usr/bin/env python3
"""A small window before the game: the choices that are made at launch.

Graphics device (Windows), 3D resolution, how the window opens, and the disc
image: whether the game has one and a button to choose it. PLAY saves them and
starts run.py: resolution
and display go to the player's profile as run.py's own flags do, the device
to config/launcher.json. Everything else is in the game's OPTIONS screens.

    python tools/local/launch_panel.py [run.py arguments...]
"""
import json
import os
from pathlib import Path
import sys

import disc_lab
import player_profiles as profiles
import gpu_auto

ROOT = Path(__file__).resolve().parents[2]
STATE = ROOT / 'config' / 'launcher.json'
SETTINGS = ROOT / 'config' / 'player-profiles.json'

# label, environment for run.py
# Both devices run in the GPU process, beside the game (gl_remote.c): OpenGL
# with PSX_GL_REMOTE=1, Direct3D 12 with PSX_GPU_DEVICE=d3d12.
DEVICES = (('opengl', 'OpenGL', {'PSX_GL_REMOTE': '1'}),
           ('d3d12', 'Direct3D 12', {'PSX_GPU_DEVICE': 'd3d12'}),
           ('vulkan', 'Vulkan', {'PSX_GPU_DEVICE': 'vulkan'}))
DEVICE_VARIABLES = ('PSX_GL_REMOTE', 'PSX_GPU_DEVICE')
DISC = ROOT / 'disc' / 'time-to-kill.cue'   # the prepared disc run.py plays
DISPLAY_LABELS = {'windowed': 'Window', 'borderless': 'Full screen, borderless', 'exclusive': 'Full screen, exclusive'}


def load_state():
    try:
        data = json.loads(STATE.read_text())
    except (OSError, ValueError):
        data = {}
    device = data.get('device') if isinstance(data, dict) else None
    return {'device': device if device in [d[0] for d in DEVICES] else 'opengl'}


def save_state(state):
    try:
        STATE.parent.mkdir(parents=True, exist_ok=True)
        tmp = Path(str(STATE) + '.tmp')
        tmp.write_text(json.dumps(state, indent=2) + '\n')
        os.replace(tmp, STATE)
    except OSError:
        pass


def scale_label(scale):
    if scale:
        return f'{scale}x ({320 * scale}x{240 * scale})' + (' original' if scale == 1 else '')
    measured = gpu_auto.cached_scale()
    return f'Auto ({measured}x on this GPU)' if measured else 'Auto (measured from the GPU)'


def launch_arguments(choice, current):
    """run.py's arguments and the environment changes for the panel's choice.
    Only what changed is passed: a resolution flag makes GRAPHICS CUSTOM, and
    the flags save to the profile being played."""
    args = []
    if choice['scale'] != current['scale']:
        args += ['--internal-scale', 'auto' if choice['scale'] == 0 else str(choice['scale'])]
    if choice['display'] != current['display']:
        args += ['--display', choice['display']]
    env = {name: None for name in DEVICE_VARIABLES}
    env.update(next(d[2] for d in DEVICES if d[0] == choice['device']))
    return args, env


def choose_disc(window):
    """The player picks their dump and it is prepared for the game. A message
    says what was wrong with a file that cannot be used. True when ready."""
    from tkinter import filedialog, messagebox
    title = 'Duke Nukem: Time to Kill'
    chosen = filedialog.askopenfilename(parent=window, title='Choose the Time to Kill disc image (USA, SLUS-00583)',
                                        filetypes=[('Disc images', '*.cue *.bin *.img *.ccd *.iso'), ('All files', '*.*')])
    if not chosen:
        return False
    path = Path(chosen)
    cue = disc_lab.sibling_with_suffix(path, '.cue') if path.suffix.lower() != '.cue' else path
    status, detail = disc_lab.classify_dump(cue or path)
    if status != 'valid':
        messagebox.showerror(title, f'That file cannot be used.\n\n{detail}', parent=window)
        return False
    validator = ROOT / 'build-tools' / ('sector_check.exe' if os.name == 'nt' else 'sector_check')
    if not validator.is_file():
        messagebox.showerror(title, 'The game is not built yet: run tools/local/build.py first.', parent=window)
        return False
    try:
        window.config(cursor='watch')
        window.update()
        disc_lab.import_disc((cue or path).resolve(), ROOT / 'disc', validator)
    except (ValueError, OSError) as exc:
        messagebox.showerror(title, f'The disc image could not be prepared.\n\n{exc}', parent=window)
        return False
    finally:
        window.config(cursor='')
    return DISC.is_file()


def ask(current):
    """The player's choice as a dict, or None when the window was closed."""
    import tkinter
    from tkinter import ttk
    window = tkinter.Tk()
    window.title('Duke Nukem: Time to Kill')
    window.resizable(False, False)
    frame = ttk.Frame(window, padding=16)
    frame.grid()
    result = {}
    rows = []

    def combo(label, values, selected):
        ttk.Label(frame, text=label).grid(row=len(rows), column=0, sticky='w', padx=(0, 12), pady=4)
        box = ttk.Combobox(frame, values=values, state='readonly', width=30)
        box.current(selected)
        box.grid(row=len(rows), column=1, sticky='ew', pady=4)
        rows.append(box)
        return box

    windows = sys.platform == 'win32'
    device = combo('Graphics device', [d[1] for d in DEVICES], [d[0] for d in DEVICES].index(current['device'])) if windows else None
    scale = combo('3D resolution', [scale_label(s) for s in profiles.INTERNAL_SCALES], profiles.INTERNAL_SCALES.index(current['scale']))
    display = combo('Display', [DISPLAY_LABELS[d] for d in profiles.DISPLAYS], profiles.DISPLAYS.index(current['display']))
    ttk.Label(frame, text='Disc image').grid(row=len(rows), column=0, sticky='w', padx=(0, 12), pady=4)
    disc = ttk.Frame(frame)
    disc.grid(row=len(rows), column=1, sticky='ew', pady=4)
    disc_state = ttk.Label(disc)
    disc_state.pack(side='left')

    def show_disc():
        ready = DISC.is_file()
        disc_state.config(text='Ready' if ready else 'Not selected', foreground='#2a7a2a' if ready else '#b03030')

    ttk.Button(disc, text='Choose...', command=lambda: (choose_disc(window), show_disc())).pack(side='right')
    show_disc()
    rows.append(disc)
    ttk.Label(frame, text='Everything else is in the game: OPTIONS.', foreground='#666').grid(row=len(rows), column=0, columnspan=2, sticky='w', pady=(8, 0))

    def play(*_):
        result.update(device=DEVICES[device.current()][0] if device else 'opengl', scale=profiles.INTERNAL_SCALES[scale.current()],
                      display=profiles.DISPLAYS[display.current()])
        window.destroy()

    button = ttk.Button(frame, text='Play', command=play, default='active')
    button.grid(row=len(rows) + 1, column=0, columnspan=2, sticky='ew', pady=(12, 0))
    window.bind('<Return>', play)
    window.bind('<Escape>', lambda *_: window.destroy())
    window.update_idletasks()
    x = (window.winfo_screenwidth() - window.winfo_width()) // 2
    y = (window.winfo_screenheight() - window.winfo_height()) // 3
    window.geometry(f'+{x}+{y}')
    button.focus_set()
    window.mainloop()
    return result or None


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    state = load_state()
    try:
        presentation = profiles.load(SETTINGS)[0]['profiles']['modernized']['presentation']
    except (OSError, ValueError, KeyError):
        presentation = {**profiles.DEFAULT_PRESENTATION, **profiles.MODE_PRESENTATION['modernized']}
    current = {'device': state['device'], 'scale': presentation['internal_scale'], 'display': presentation['display']}
    try:
        choice = ask(current)
    except Exception as exc:   # no display, no Tk: launch as before
        print(f'launch panel unavailable ({type(exc).__name__}); launching with the saved settings', file=sys.stderr)
        choice = current
    if choice is None:
        return 0
    save_state({'device': choice['device']})
    args, env = launch_arguments(choice, current)
    for name, value in env.items():
        if value is None:
            os.environ.pop(name, None)
        else:
            os.environ[name] = value
    import run
    return run.main(args + argv)


if __name__ == '__main__':
    raise SystemExit(main())
