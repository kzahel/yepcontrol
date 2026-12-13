import { expect, it } from "vitest";
import { parseCommand, requireCapability } from "../src/commands.js";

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
