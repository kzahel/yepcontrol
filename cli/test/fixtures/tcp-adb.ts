import { RemoteSession } from "@remote/client/control-session";
import type { Command } from "@remote/protocol/control";
import { Store } from "../../src/store.js";

const tcpAdb = { allowed: true, armed: false, autoArm: false, port: 5555 };
Store.load = async () =>
  ({
    identity: {},
    select: (id?: string) => ({
      grant: { id },
      origin: "https://example.test",
    }),
  }) as never;
RemoteSession.connect = async (_identity, grant) =>
  ({
    state: grant.id === "legacy" ? {} : { tcpAdb },
    session: {
      connected: true,
      close() {},
      async command(command: Command) {
        if (command.op !== "tcpAdb" || grant.id === "legacy")
          throw new Error("Unexpected command");
        const ok = command.action !== "arm";
        return {
          ...tcpAdb,
          id: 2,
          kind: "tcpAdb",
          port: command.port ?? 5555,
          paired: true,
          ok,
          state: ok ? "Ready" : "Wi-Fi required",
          reason: ok ? "ok" : "wifi_required",
        };
      },
    },
  }) as never;
await import("../../src/main.js");
