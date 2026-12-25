/** One message: the library decides (the chat model, then the rules). Replies are templates. The mod does the work. */
import { randomUUID } from 'node:crypto';
import { createAgent } from '../vendor/effects/agent.js';
import { ChatClient, HF_ROUTER } from '../vendor/effects/chat.js';
import { DeciderChain } from '../vendor/effects/decider.js';
import { LlmDecider } from '../vendor/effects/deciders/llm.js';
import { RulesDecider } from '../vendor/effects/deciders/rules.js';
import { describeCall } from '../vendor/effects/describe.js';
import { refusal, type BlockReason } from '../vendor/effects/guard.js';
import { PIP, type Persona } from '../vendor/effects/persona.js';
import { writeReply } from '../vendor/effects/reply.js';
import type { ActionCall, TurnInput } from '../vendor/effects/types.js';
import type { Budget, Usage } from './budget.js';
import type { Action } from './catalogue.js';

export const MAX_CALLS = 2;
const REPLY_MAX = 200;

export const WISP: Persona = {
  ...PIP,
  name: 'Wisp',
  character: 'a small friendly builder spirit',
  audience: 'children and families',
  about: 'Building things in this block world (houses, cabins, towers, walls, bridges, fountains, wells, pyramids, campfires, paths and gardens), taking the last one back, '
    + 'changing the time of day and the weather, handing out blocks, making the ground flat, lighting up dark places, and how the game or the helper works.',
};

const HELP = 'I can build houses, towers, bridges and more, undo it, change time and weather, give blocks, flatten ground and light it up.';
const EXAMPLES = 'Try "build me a small house" or "undo".';

export type Kind = 'act' | 'chat' | 'clarify' | 'blocked';
export interface Said {
  kind: Kind;
  calls: Pick<ActionCall, 'action' | 'params'>[];
  reply: string;
}
export type Outcome = { ok: true; said: Said; usage: Usage } | { ok: false; error: 'budget_spent' | 'unavailable'; usage: Usage };

/** At most 200 characters, cut at a sentence or a word. */
export function short(reply: string): string {
  if (reply.length <= REPLY_MAX) return reply;
  const cut = reply.slice(0, REPLY_MAX);
  const end = Math.max(cut.lastIndexOf('. '), cut.lastIndexOf('! '), cut.lastIndexOf('? '));
  return end > 40 ? cut.slice(0, end + 1) : `${cut.slice(0, cut.lastIndexOf(' '))}`;
}

export function doneText(calls: ActionCall[], actions: readonly Action[]): string {
  const parts = calls.flatMap((call) => {
    const spec = actions.find((a) => a.id === call.action);
    if (!spec) return [];
    const said = describeCall(call, spec, []);
    return [call.params.amount === '1' ? said.replace(/^Here are\b/, 'Here is') : said];
  });
  const joined = parts.join(' and ');
  return joined ? `${joined}!` : 'On it!';
}

export interface Turns {
  run(text: string, summary: string): Promise<Outcome>;
}

export function makeTurns(options: { actions: Action[]; budget: Budget; fetch: typeof fetch; hfToken: string | undefined; model: string }): Turns {
  const { actions, budget, hfToken, model } = options;
  return {
    async run(text, summary) {
      const meter = budget.meter(options.fetch);
      const { usage } = meter.state;
      if (!hfToken) return { ok: false, error: 'unavailable', usage };
      const client = new ChatClient({ apiKey: hfToken, baseUrl: HF_ROUTER, model, fetch: meter.fetch });
      // A new agent for each message: nothing anyone said is remembered.
      const agent = createAgent({
        actions, persona: WISP, deciders: [new LlmDecider(client), new RulesDecider()], client: null, engine: null,
        guard: { requireModel: true }, maxCalls: MAX_CALLS, maxSteps: MAX_CALLS, help: HELP,
      });
      const input: TurnInput = { text, speaker: 'player', sessionId: randomUUID(), history: [], context: { summary, candidates: [] } };
      const decision = await agent.decide(input);
      await meter.settled();

      const reason = decision.blocked?.reason as BlockReason | undefined;
      if (meter.state.refused) return { ok: false, error: 'budget_spent', usage };
      // No model could check the message.
      if (reason === 'unchecked') return { ok: false, error: 'unavailable', usage };

      let reply: string;
      if (decision.kind === 'blocked') {
        reply = refusal(reason ?? 'off_topic', WISP, EXAMPLES);
      } else if (decision.kind === 'act') {
        reply = `${doneText(decision.calls, actions)}${decision.question ? ` ${decision.question}` : ''}`;
      } else {
        reply = (await writeReply(input, decision, undefined, { actions, persona: WISP, chain: new DeciderChain([]), client: null, guard: {}, help: HELP })).reply;
      }
      const calls = decision.kind === 'act' ? decision.calls.slice(0, MAX_CALLS).map(({ action, params }) => ({ action, params })) : [];
      return { ok: true, said: { kind: decision.kind, calls, reply: short(reply) }, usage };
    },
  };
}
