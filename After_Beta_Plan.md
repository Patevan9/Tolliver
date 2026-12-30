# After the beta: renovate Tolliver, do not rebuild him

Agreed by Patrick on December 29, 2026 as the plan for after the closed beta.
**Plan only. Nothing here is started, and each step needs Patrick's go-ahead.**

Why not start over: a rebuild would stop the beta and lose a year of fixes found on a real phone.

## Always kept
His face, movement, personality, memories, working offline, and asking before he changes anything.

## Order
1. **Finish the closed beta first.**
2. **Split up `MainActivity`** in small steps (listening, seeing, talking, thinking), one at a time, with a test on Patrick's phone after each. Same behavior before and after. Details: `MainActivity Cleanup.md`.
3. **Make his offline brain easy to swap**, then move its download to Google Play.
   - Remove the old brain file after a swap (about 1.1 GB).
   - Keep using the old brain until the new one is ready.
   - Try his personality with a new brain before anyone gets it.
   - Keep the public GitHub `model-v1` release until Play delivery is proven. Only then can the repository be made private.
4. **Gather all his words in one place, then add Spanish.** Take extra care with how he saves memories. A real Spanish speaker tries him first.

## Along the way
- Remove leftover test tools and unused code.
- Untangle overlapping timers and rules, like the ones that blocked "welcome back".
- Rely less on exact phrases, letting his brain help work out what people mean.
- Add automatic tests of whole conversations.
- Possible: a profanity filter, so he never says strong swear words, even when told to repeat one (he did in a December 30 test of bundle 1013). Afterwards, redo the content rating's language answer.

## Separate plans, unchanged
`Licensing_Plan.md`, `Cloud_AI_Plan.md`.
