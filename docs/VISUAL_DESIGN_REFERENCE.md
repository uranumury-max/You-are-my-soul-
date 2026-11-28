# Visual design reference — عالمنا الخاص

The user's supplied eight-screen collage is the visual direction for the finished Android app. It is a design reference, not a literal screen to embed in the APK.

## Shared visual language
- Deep black/indigo night sky with layered violet and magenta nebulae, subtle stars, luminous pink hearts, and restrained warm-gold accents.
- Soft glass-like cards: generous rounded corners, dark translucent purple surfaces, delicate rose/gold outlines, and gentle glow rather than flat default Material surfaces.
- Arabic fusha throughout the interface, right-to-left layout, readable contrast, and comfortable touch targets on compact phones.
- A five-destination bottom navigation: العالم، الربط، الذكريات، لحظاتنا، الإعدادات. Secondary experiences live inside لحظاتنا or are launched from the home screen.
- Motion should feel calm and intentional: orbital paths, breathing light, drifting stars, flower sway, and short page transitions. Avoid constant high-intensity motion or heavy effects that harm battery and accessibility.
- Keep the relationship-duration counter (set by the couple) separate from the shared journey clock. The reference shows 136 relationship days while the journey/scene progression is at day 12; scene unlocks and the 7/10/12/15/20-day milestones must follow the owner's shared journey start date, not the anniversary counter.

## Reference screens to preserve
1. Home: a large luminous orbital heart above two quiet silhouettes, the relationship-day counter in a prominent rounded panel, and direct access to shared moments and the 21-scene gallery.
2. Pairing: a glowing link motif, the stable nine-digit device code, clear owner/partner identity fields, and a visible request/approval state.
3. Memories: an intimate gallery-like arrangement with image tiles, heart accents, and a clear shared-album state.
4. Messages: readable sender bubbles, timestamps, and a low-profile composer anchored at the bottom.
5. Experiences: a compact, visually rich list of the garden, daily question, surprise, journey, future capsule, shared canvas, reconciliation, messages, and animation gallery.
6. Journey: a luminous flower/rose scene with a moonlit garden and a distinct progress marker.
7. Daily content: a focused question card and a glowing surprise card; reveal shared answers only after both participants have answered.
8. Keepsakes: a locked future-capsule card, a shared drawing surface with a visible palette, and a tender reconciliation entry.

## Acceptance checks
- The real Android screens—not a static collage—must express this hierarchy and atmosphere.
- Every screen remains functional, scrollable where needed, and usable with Arabic RTL.
- The five primary destinations fit without cramped labels; secondary screens remain discoverable.
- The 21 scenes retain their separate animated identities and progressive unlock rules.
- Scene motion matches each title (butterflies, luminous sea waves, story tree, heart rain, and other distinct motifs); date-driven counters, scenes, daily questions, and surprises refresh at UTC midnight without requiring an app restart. A new day's question must not prefill yesterday's answer.
- Final visual acceptance requires installing the APK on a physical Android phone and reviewing the actual rendered screens; CI alone cannot certify visual fidelity.
