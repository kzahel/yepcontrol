import socket
import tempfile
import threading
import unittest
from pathlib import Path

import owned_emulator


def listener():
    server = socket.socket()
    server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    server.bind(("127.0.0.1", 0))
    server.listen()
    return server, server.getsockname()[1]


class OwnedEmulatorTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.devices = Path(folder.name) / "devices"
        self.adb = Path(folder.name) / "adb"
        self.adb.write_text(f'#!/bin/sh\ncat "{self.devices}"\n')
        self.adb.chmod(0o700)
        self.list()

    def list(self, *rows):
        self.devices.write_text("\n".join(["List of devices attached", *rows, ""]))

    def test_live_listener_is_occupied(self):
        server, port = listener()
        with server:
            self.assertTrue(owned_emulator.port_in_use(port))
        self.assertFalse(owned_emulator.port_in_use(port))

    def test_finished_connections_do_not_occupy_the_port(self):
        server, port = listener()
        with server, socket.create_connection(("127.0.0.1", port)) as client:
            # The emulator side closes first, which leaves TIME_WAIT on its port.
            server.accept()[0].close()
            client.recv(1)
        with socket.socket() as plain, self.assertRaises(OSError):
            plain.bind(("127.0.0.1", port))
        self.assertFalse(owned_emulator.port_in_use(port))

    def test_selector_matches_exactly_in_any_state(self):
        self.list("emulator-5606\toffline", "emulator-56060\tdevice")
        self.assertTrue(owned_emulator.selector_listed(str(self.adb), "emulator-5606"))
        self.assertFalse(owned_emulator.selector_listed(str(self.adb), "emulator-5604"))

    def test_release_waits_for_adb_to_drop_the_selector(self):
        server, port = listener()
        server.close()
        self.list(f"emulator-{port}\toffline")
        self.assertFalse(owned_emulator.wait_released(str(self.adb), port, 0.3))
        departure = threading.Timer(0.5, self.list)
        departure.start()
        self.addCleanup(departure.join)
        self.assertTrue(owned_emulator.wait_released(str(self.adb), port, 10))


if __name__ == "__main__":
    unittest.main()
