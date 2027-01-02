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

## Idea: describe what he sees (Patrick, December 30, 2026; not approved to build)
- Goal, in Patrick's words: "I see a green tree out the window and a picture frame on the wall to the right of the window."
- Today's object spotter gives single words for the whole picture: no positions, no colors, no "on the wall". It cannot be stretched to do this; it needs a model that looks at a picture and writes a sentence.
- Preferred: a small one that runs on the phone, as an optional download, so pictures never leave it. Unknown until measured: download size, seconds per answer, heat, and how often it makes things up. Check its license allows selling.
- Alternative: optional cloud AI with the user's own key. That sends a picture off the phone, so it needs Patrick's approval, clear consent each time, and new privacy and Data Safety answers.
- Keep: say so when unsure, no remarks on what people wear, left and right from the user's side.
- "Patrick, and somebody on your left" belongs here too. Face positions are already known, so that part needs no new model. On hold with the rest.

## Idea: keep what he learns from cloud AI (Patrick, January 2, 2027; added to the plan, not approved to build)
- He cannot retrain his own brain on a phone. He can keep a useful answer as a note and use it later, even offline.
- He always asks first: "Would you like me to remember that?" Nothing is kept without a yes.
- Each note says where it came from, because cloud AI can be wrong. Notes never change what he knows about people.
- The person can see every note and delete it. Notes are erased by Reset Memory and included in a saved memory file.
- Check first: each provider's terms on keeping and reusing its answers. Do it with the Claude and OpenAI work.
