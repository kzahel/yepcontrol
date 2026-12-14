import { RemoteSession } from "@remote/client/control-session";
import type { Identity } from "@remote/protocol";
import type { Grant } from "@remote/protocol/enrollment";
import { expect, it, vi } from "vitest";
import { phoneLane } from "../../client/test/phone.js";
import { AgentSession } from "../src/agent-session.js";
import { parseCommand, requireCapability } from "../src/commands.js";
import { MediaJobs } from "../src/media-jobs.js";

it("refuses out-of-scope operations and malformed input before dispatch", () => {
  for (const v of [
    { op: "unlock", pin: "1234" },
    { op: "directOffer", sdp: "v=0\r\n" },
    { op: "tap", scene: 0, x: 1, y: 2 },
    { op: "tap", scene: 1, x: NaN, y: 2 },
    { op: "navigation", action: "shutdown" },
    { op: "text", text: 5 },
    { op: "capture", extra: true },
  ])
    expect(() => parseCommand(v)).toThrow();
  expect(parseCommand({ op: "text", text: "Hello 🌞" })).toEqual({
    op: "text",
    text: "Hello 🌞",
  });
});

it("gates semantic commands before sending to a legacy public host", () => {
  const snapshot = parseCommand({ op: "snapshot" });
  expect(() => requireCapability(snapshot, {})).toThrow("Update YepControl");
  expect(requireCapability(snapshot, { a11y: 1 })).toEqual(snapshot);
  expect(requireCapability(parseCommand({ op: "status" }), {})).toEqual({
    op: "status",
  });
});

it("requires the new capability only for extended observation and large references", () => {
  for (const request of [
    { op: "snapshot", maxNodes: 1024 },
    { op: "query", selector: { name: "Next" } },
    { op: "nodeClick", observation: "0".repeat(32), node: 200 },
  ]) {
    const command = parseCommand(request);
    expect(() => requireCapability(command, { a11y: 1 })).toThrow(
      "Update YepControl",
    );
    expect(requireCapability(command, { a11y: 1, a11yQuery: 1 })).toEqual(
      command,
    );
  }
  expect(() => parseCommand({ op: "snapshot", maxMatches: 10 })).toThrow();
  expect(() =>
    parseCommand({ op: "query", selector: { text: "Next" }, anything: 1 }),
  ).toThrow();
});

it("accepts only the typed TCP ADB actions and optional bounded integer port", () => {
  for (const request of [
    { op: "tcpAdb", action: "status" },
    { op: "tcpAdb", action: "arm", port: 1024 },
    { op: "tcpAdb", action: "disarm", port: 65535 },
  ])
    expect(parseCommand(request)).toEqual(request);
  for (const request of [
    { op: "tcpAdb" },
    { op: "tcpAdb", action: "shell" },
    { op: "tcpAdb", action: ["arm"] },
    { op: "tcpAdb", action: "arm", port: null },
    { op: "tcpAdb", action: "arm", port: "5555" },
    { op: "tcpAdb", action: "arm", port: 1023 },
    { op: "tcpAdb", action: "arm", port: 5555.5 },
    { op: "tcpAdb", action: "arm", port: 65536 },
    { op: "tcpAdb", action: "arm", host: "example.test" },
  ])
    expect(() => parseCommand(request)).toThrow();
});

it("accepts focus conditions with a11yQuery 1 and rejects non-booleans locally", () => {
  for (const selector of [
    { focused: true },
    { focusable: false },
    { role: "android.widget.Button", focused: false, focusable: true },
  ]) {
    const request = { op: "query", selector };
    expect(
      requireCapability(parseCommand(request), { a11y: 1, a11yQuery: 1 }),
    ).toEqual(request);
    expect(() => requireCapability(parseCommand(request), { a11y: 1 })).toThrow(
      "Update YepControl",
    );
  }
  for (const selector of [
    { focused: "true" },
    { focusable: 1 },
    { focusable: null },
  ]) {
    expect(() => parseCommand({ op: "query", selector })).toThrow(
      "Invalid UI selector",
    );
  }
});

it("reports a 0.14.0 focus query refusal and can send a D-pad key on the same session", async () => {
  const parent = new AbortController();
  const rejectedQuery = vi.fn();
  const phone = phoneLane(false, (command) => {
    if (command.op !== 29) return false;
    rejectedQuery(command.id);
    phone.reply(command.id, 2, new Uint8Array([4]));
    return true;
  });
  Object.assign(phone.state, { a11y: 1, a11yQuery: 1, remoteKeys: ["down"] });
  phone.state.device.app = "0.14.0";
  const { session, state } = await RemoteSession.connect(
    {} as Identity,
    {} as Grant,
    () => {},
    parent.signal,
    { open: async () => phone },
  );
  const jobs = new MediaJobs(session, state, parent.signal);
  const output: unknown[] = [];
  const failed = vi.fn();
  const agent = new AgentSession(
    session,
    state,
    jobs,
    parent.signal,
    async (value) => {
      output.push(value);
    },
    failed,
  );
  try {
    await agent.accept(
      '{"id":"focus","op":"query","selector":{"focused":true}}',
    );
    await agent.accept('{"id":"down","op":"key","key":"down"}');
    await agent.finish();

    expect(output).toEqual([
      {
        id: "focus",
        ok: false,
        reply: {
          id: expect.any(Number),
          kind: "result",
          code: 4,
          message: "This action is unavailable",
        },
      },
      {
        id: "down",
        ok: true,
        reply: {
          id: expect.any(Number),
          kind: "result",
          code: 0,
          message: "Done",
        },
      },
    ]);
    expect(rejectedQuery).toHaveBeenCalledOnce();
    expect(session.connected).toBe(true);
    expect(failed).not.toHaveBeenCalled();
  } finally {
    session.close();
  }
});
