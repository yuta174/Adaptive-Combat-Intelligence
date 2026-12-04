# Mob × learned skill coverage checkpoint

Treat registry coverage, ACI opt-in eligibility, and an observed gameplay effect as separate facts. A declared adapter alone is not a tested mob/skill pair. A negative result from this controlled fixture does not demonstrate that some other mod cannot cast the skill.

| Mob | Learned mode | Required handoff | Fixture |
|---|---|---|---|
| Owned TR Nightmares Kijin | Spiritual Lightning Lance 0 | Nightmares subordinate and projectile opt-ins; NightmareUtils must not own this skill's autocast | KijinFixture |
| Wild TR Nightmares Kijin | Spiritual Lightning Lance 0 | No ACI handoff | KijinFixture, negative control |
| Owned TR Nightmares Ogre | Healer 0 | Nightmares subordinate opt-in; NightmareUtils must not own this skill's autocast | KijinFixture |
| Base Tensura Goblin | Healer 0 | Default base Tensura eligibility; no NightmareUtils handoff | KijinFixture |
| Enlightened Ogre, Oni branches and Divine Fighter | Unverified | Not enrolled by this change | Next audit batch |

The fixture operates on real entity types with real storage and skill callbacks. Target and positioning are controlled; spontaneous target acquisition, organic learning, and real-player ownership are separate tests.
