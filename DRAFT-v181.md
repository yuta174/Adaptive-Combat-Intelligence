# ACI source draft v181 (unverified)

This public development snapshot combines the source baseline from ACI 0.1.253
with the v181 source overlay. v181 identifies the source checkpoint, not a mod
version or a release. No build artifact is included. The draft has not been
compiled, runtime-tested, or approved for a live server.

- Catalog: 1,719 skills.
- Source mappings: 790 (46.0%), including 394 in the separate verified baseline.
- New draft mappings: 396, of which 326 are active/toggle routes and 70 are
  native response/passive routes. A mapping may cover only a supported mode.
- 588 entries remain unresolved in the original unsupported-skill cohort.

Third-party dependencies are not bundled. Review build.gradle for the local
dependency configuration. Keep the draft separate from any installed build.
