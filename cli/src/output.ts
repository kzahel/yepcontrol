import { once } from "node:events";
import { type Reply, resultMessage } from "@remote/protocol/control";

export function serializeReply(reply: Reply): unknown {
  if (reply.kind === "image")
    return { ...reply, jpeg: Buffer.from(reply.jpeg).toString("base64") };
  if (reply.kind === "result")
    return { ...reply, message: resultMessage(reply.code) };
  return reply;
}

export function replyOk(reply: Reply): boolean {
  if (reply.kind === "result") return reply.code === 0;
  if (reply.kind === "tcpAdb") return reply.ok;
  return true;
}

/** Bound backpressure and release the pipe on cancellation; never retry a reply. */
export async function output(value: unknown, signal: AbortSignal) {
  signal.throwIfAborted();
  const deadline = AbortSignal.any([signal, AbortSignal.timeout(30000)]);
  try {
    if (!process.stdout.write(`${JSON.stringify(value)}\n`))
      await once(process.stdout, "drain", { signal: deadline });
    signal.throwIfAborted();
  } catch (error) {
    process.stdout.destroy();
    throw error;
  }
}
