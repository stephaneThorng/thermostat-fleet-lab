# Code design

How classes and functions are shaped, whatever the layer. Read before writing or reshaping a class.

### CODE-001 — Composition over inheritance
**SHOULD.** Reuse behaviour by holding an object and delegating to it, or by passing a function. Use inheritance only
to implement an interface or to declare a closed hierarchy of data. No base class shared "to avoid duplication", no
class extended to override one method.
*Why:* a subclass depends on every detail of its parent; a delegate depends only on an interface.
*Checked by:* review.

```
a menu cache that inherits from the SQL menu repository     ✘  depends on every detail of the SQL code
a menu cache that wraps any implementation of the interface  ✔  works with any of them (PRAC-009)
```

### CODE-002 — No boolean flag parameter
**SHOULD.** A boolean parameter that changes what a method does is replaced by two methods, or by a closed set of
options when there are more than two behaviours.
*Why:* the call site says what happens; `load(id, true)` says nothing.
*Checked by:* review.

```
loadStock(lines, true)                  ✘
lockStock(lines)  /  readStock(lines)   ✔
```

### CODE-003 — A method changes state or answers a question, not both
**SHOULD.** A query returns information and changes nothing. A command changes state and returns at most its own
outcome (the typed result of CONS-005, the identifier it created).
*Why:* reading never surprises with a side effect, and a command's effect is visible at its call site.
*Checked by:* review.

### CODE-004 — Short, flat functions
**SHOULD.** One level of abstraction per method. Guard clauses and early returns instead of nested conditions. By
default, split a method of more than about twenty lines or with more than two levels of nesting (a repository sets
its own thresholds in `AGENTS.md`).
*Why:* a reader understands the method without scrolling or tracking branches.
*Checked by:* review.

### CODE-005 — No magic values
**SHOULD.** Codes, statuses and categories are a closed type, never free strings compared in the code. A literal with a
business meaning (a limit, a duration, a rate) is a named constant or comes from configuration.
*Why:* the compiler finds every use, and a typo does not create a new status.
*Checked by:* review.

### CODE-006 — Money is an integer amount in minor units, with its currency
**SHOULD.** Amounts are held and computed as integers in minor units (cents) with their currency, in one value object.
Never a floating-point type. Rounding happens in one stated place, with a stated rule.
*Why:* floating point cannot represent 0.10 exactly, and two currencies must never be added.
*Checked by:* review.

### CODE-007 — An exception is never swallowed
**MUST.** A caught exception is either turned into an expected result, or rethrown wrapped with context and its
cause. Catching the most general exception type is allowed only in the single error mapping of an inbound boundary
(CONS-005). An empty `catch`, or one that only logs and goes on, is a bug.
*Why:* a lost exception turns a clear failure into wrong data, later and elsewhere.
*Checked by:* review.
