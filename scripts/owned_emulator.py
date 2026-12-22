"""Selector ownership for acceptance runners that start their own emulator."""
import socket
import subprocess
import time


def selector_listed(adb, serial):
    devices = subprocess.check_output([adb, "devices"], text=True, timeout=30)
    return any(row.split("\t")[0] == serial for row in devices.splitlines())


def port_in_use(port):
    """Whether something still listens on the port, as the emulator will see it.

    The emulator binds with SO_REUSEADDR. Without it, connections the adb server
    held to a finished emulator (TIME_WAIT) look like an occupied port for up to
    a minute. With it, a live listener is still refused.
    """
    with socket.socket() as probe:
        probe.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try:
            probe.bind(("127.0.0.1", port))
        except OSError:
            return True
    return False


def occupied(adb, port):
    return selector_listed(adb, f"emulator-{port}") or port_in_use(port) or port_in_use(port + 1)


def wait_released(adb, port, seconds=30):
    """After the owned emulator exits, wait for adb to drop it and its ports to close."""
    deadline = time.monotonic() + seconds
    while occupied(adb, port):
        if time.monotonic() >= deadline:
            return False
        time.sleep(0.2)
    return True
