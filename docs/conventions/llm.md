# Language models (optional)

For repositories whose application calls a language model or exposes tools to one. Read before changing a prompt, a
tool or the agent. The other files of the core still apply: the model is one more outside system.

### LLMS-001 — The model is reached through an interface the application owns
**SHOULD.** The application talks to the model through an interface it owns. The provider's library appears only in
the code that implements that interface and in the composition place (ARCH-005). Tools called by the model are entry
points, like HTTP routes: they call business operations, never storage directly.
*Why:* the provider, the model or the prompt technique can change without touching business code.
*Checked by:* the repository's dependency check if it has one (ARCH-006), review.

### LLMS-002 — Prompts are code: versioned, reviewed and tested
**SHOULD.** System prompts and tool descriptions live in the source, change through reviewed changes, and have a test
that checks the instructions the application relies on (each tool is described, the hard rules are present).
*Why:* a prompt drives behaviour as much as code does, and a silent edit changes production.
*Checked by:* test, review.

### LLMS-003 — Model output is untrusted input
**MUST.** What the model returns, tool arguments included, is parsed and validated at the boundary like any external
input (PRAC-004, PRAC-015). It never carries identity (PRAC-006), and is never executed, interpolated into a query
or rendered unescaped.
*Why:* a prompt injection controls the model's output.
*Checked by:* review.

### LLMS-004 — Tool results are compact payloads with distinct outcomes
**SHOULD.** A tool returns a payload type of its own with only the fields the model needs, with bounded lists, and
one distinct case per expected outcome (found, not found, invalid input), never a business object (ARCH-004).
*Why:* every field costs tokens and attention; an ambiguous result makes the model guess.
*Checked by:* review.

### LLMS-005 — Cost and abuse are bounded
**SHOULD.** Inputs are checked before reaching the model (length, guardrails). Tokens per message and per conversation
are capped, model calls are rate-limited per user (OPER-001), and token usage is logged per call.
*Why:* each message costs money, and a public chatbot is an open door to abuse.
*Checked by:* review.

### LLMS-006 — Agent behaviour is evaluated before a prompt or model change
**SHOULD.** A set of evaluation conversations, with their expected tool calls and answer criteria, runs against the
real model on demand (outside the default build: cost and non-determinism). Its results are compared before merging a
change to a prompt, a tool description or the model.
*Why:* unit tests cannot tell whether the model still picks the right tool.
*Checked by:* review (the evaluation results are attached to the change).
