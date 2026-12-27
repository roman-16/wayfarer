---
name: design
description: Run a Wayfarer design session - take the next open question in design/, research how games and mods answer it, offer options with a recommendation, and write the user's answer back as a settled decision. Use when the user asks to continue the design, work on the vision, story, world or a mechanic, or answer an open design question. A design session writes documents in design/ only.
---

# Design

`design/` decides what Wayfarer becomes. A session moves one to three questions from Open to Settled.

## Start

1. Read `design/README.md` for Next and `design/vision.md` whole: its Settled decisions bind every answer.
2. Take the question the user names, or Next. When it needs another question that is still open, take that one first.

## Work a question

- **Research before proposing**: how other games and mods answer it, with the `web` skill; what Minecraft 1.21.1, NeoForge and the pack's mods can do, from `just sources` and the mods' pages, never from memory. Mark what was not verified.
- **Show it as play.** Each option is what the player sees and does: a moment of play, a chat line, a screen. Mechanism comes after, if at all.
- **Use plain words.** The user is a software developer, not a game developer: explain a game-design term the first time it comes up.
- **Numbers**: one that tunes something is a power of two or a sum of two such; one that means something stays as it is.
- **Say how the player learns it**: what the screen tells someone who knows only vanilla, which key or click it takes, what shows it works, and what changes alone and with teammates, since about half the players play alone.
- **Name the edge cases**: what happens when the player walks off, logs out, dies, reloads the world, or a teammate does the opposite.
- **Recommend one**, lead with it and its reason, then ask with the `questionnaire` tool.

## Write it down

- The answer goes under Settled in its document, as the player meets it, with its edge cases and its why. It leaves Open. A subject without a document gets one, listed in `design/README.md`.
- A question the answer raises goes under Open with the next free number.
- A Settled decision changes only when the user reopens it; a new direction reopens whatever it contradicts, and every document it touches is rewritten to fit.
- Update Next in `design/README.md`.

## Bounds

Never settle what the user did not decide. End with what was settled, what was opened and what is Next.
