import json
import pathlib
import sys

PHASES = ("handshake", "status", "login", "configuration", "play")


def entries_by_id(entries):
    return [name for name, _ in sorted(entries.items(), key=lambda item: item[1]["protocol_id"])]


def state_key(name, state):
    properties = ",".join(f"{key}={value}" for key, value in sorted(state.get("properties", {}).items()))

    return f"{name}[{properties}]"


def block_states(blocks):
    states = {}

    for name, block in blocks.items():
        for state in block["states"]:
            states[state["id"]] = state_key(name, state)

    if sorted(states) != list(range(len(states))):
        raise SystemExit("Block state ids are not contiguous")

    return [states[index] for index in range(len(states))]


def main():
    if len(sys.argv) != 4:
        raise SystemExit("usage: generate_tables.py <legacy reports dir> <current reports dir> <output dir>")

    legacy  = pathlib.Path(sys.argv[1])
    current = pathlib.Path(sys.argv[2])
    output  = pathlib.Path(sys.argv[3])

    output.mkdir(parents=True, exist_ok=True)

    packets = json.loads((legacy / "packets.json").read_text(encoding="utf-8"))
    lines   = []

    for phase in PHASES:
        for flow in sorted(packets[phase]):
            lines.append(f"@ {phase} {flow}")
            lines.extend(entries_by_id(packets[phase][flow]))

    (output / "packets.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")

    old_registries = json.loads((legacy / "registries.json").read_text(encoding="utf-8"))
    new_registries = json.loads((current / "registries.json").read_text(encoding="utf-8"))
    lines          = []

    for key in sorted(old_registries):
        if key not in new_registries:
            continue

        old_names = entries_by_id(old_registries[key]["entries"])
        new_names = entries_by_id(new_registries[key]["entries"])

        if new_names[:len(old_names)] == old_names:
            continue

        lines.append(f"@ {key}")
        lines.extend(old_names)

    (output / "registries.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")

    states = block_states(json.loads((legacy / "blocks.json").read_text(encoding="utf-8")))

    (output / "block_states.txt").write_text("\n".join(states) + "\n", encoding="utf-8")


main()
