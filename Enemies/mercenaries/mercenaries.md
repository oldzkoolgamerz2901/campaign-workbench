# Mercenaries

*The Oak Hammer Company* — **campaign reskins**, built from *Monster Manual* (2024) statblocks already
transcribed in this folder's neighbours. **No scan of its own.**

**The Oak Hammer Company**, operating out of Greycove and holding Halvard's End. Seven ranks, from the
gun crew to the officer who runs it. Who they are — name, sigil, history — is in
[`../../Factions/oak_hammer_company.md`](../../Factions/oak_hammer_company.md).

**The names stay generic on purpose.** The blocks and their cards are *Mercenary* + rank, not
*Oak Hammer* + rank, so the seven also work as hired swords anywhere else.

---

## What was changed, and what wasn't

**Every number is the book's.** Hit points, AC, attacks, saves, CR and XP are copied unchanged
from the base block. That's the whole point: **the XP values stay valid for the DMG 2024 budget**,
so encounters built with these stay inside the source rule in
[`../../../Rules&Instructions/encounter_conventions.md`](../../../Rules&Instructions/encounter_conventions.md).

Only these things change:

| Change | Applies to | Why |
| --- | --- | --- |
| **Name** — "Mercenary" + rank | All seven | Campaign fit |
| **Wording** — "the gladiator" → "the champion" and so on | All seven | Follows the name |
| **Creature type Fey (Goblinoid) → Humanoid** | Mercenary Captain only | The base block is a hobgoblin |
| **Darkvision 60 ft. removed** | Mercenary Captain only | Humans don't have it |
| **Languages Common, Goblin → Common** | Mercenary Captain only | Same reason |
| **Alignment Lawful Evil → Neutral** | Mercenary Captain only | Matches the other six, all Neutral in the book |

> ⚠ **The Captain's type change is mechanical, not just cosmetic.** As Humanoid, anything that
> checks for Fey no longer affects it — *Protection from Evil and Good*, for one. Losing darkvision
> matters at night. None of this changes CR in any meaningful
> way, but it's recorded here so it gets ruled the same way every time.
>
> The Captain keeps the **poison damage** on its greatsword and longbow. Read it as poisoned
> blades — a mercenary habit, not a hobgoblin one.
>
> The Footsoldier keeps the Knight's **Radiant damage** on its greatsword and crossbow, unchanged.
> *How to read it in the fiction: not decided.*

| Rank | Base block | CR · XP | Source |
| --- | --- | --- | --- |
| Mercenary Deckhand | Tough | 1/2 · 100 | [toughs.md](../toughs/toughs.md) |
| Mercenary Footsoldier | Knight | 3 · 700 | [knights.md](../knights/knights.md) |
| Mercenary Scout | Scout Captain | 3 · 700 | [scouts.md](../scouts/scouts.md) |
| Mercenary Captain | Hobgoblin Captain | 3 · 700 | [hobgoblins.md](../hobgoblins/hobgoblins.md) |
| Mercenary Champion | Gladiator | 5 · 1,800 | [gladiators.md](../gladiators/gladiators.md) |
| Mercenary Mage | Mage | 6 · 2,300 | [mages.md](../mages/mages.md) |
| Mercenary Commander | Warrior Commander | 10 · 5,900 | [warriors.md](../warriors/warriors.md) |

**If a base block's transcription is ever corrected, correct it here too.** This file is a copy,
not a link.

---

## Mercenary Deckhand

*Medium or Small Humanoid, Neutral* — base: **Tough**

> Added on 25 October 2026 as the ship's cannon crew. Unchanged from the Tough except the name.

**AC** 12 · **Initiative** +1 (11) · **HP** 32 (5d8 + 10) · **Speed** 30 ft.

| | Score | Mod | Save | | Score | Mod | Save | | Score | Mod | Save |
|---|---|---|---|---|---|---|---|---|---|---|---|
| STR | 15 | +2 | +2 | DEX | 12 | +1 | +1 | CON | 14 | +2 | +2 |
| INT | 10 | +0 | +0 | WIS | 10 | +0 | +0 | CHA | 11 | +0 | +0 |

**Gear** Heavy Crossbow, Leather Armor, Mace
**Senses** Passive Perception 10 · **Languages** Common
**CR** 1/2 (XP 100; PB +2)

### Traits
- **Pack Tactics.** The deckhand has Advantage on an attack roll against a creature if at least
  one of the deckhand's allies is within 5 feet of the creature and the ally doesn't have the
  Incapacitated condition.

### Actions
- **Mace.** *Melee Attack Roll:* +4, reach 5 ft. *Hit:* 5 (1d6 + 2) Bludgeoning damage.
- **Heavy Crossbow.** *Ranged Attack Roll:* +3, range 100/400 ft. *Hit:* 6 (1d10 + 1) Piercing
  damage.

---

## Mercenary Footsoldier

*Medium or Small Humanoid, Neutral* — base: **Knight**

> Rebased on 24 October 2026 from the Warrior Infantry (CR 1/8), which session 01 found no
> threat at all.

**AC** 18 · **Initiative** +0 (10) · **HP** 52 (8d8 + 16) · **Speed** 30 ft.

| | Score | Mod | Save | | Score | Mod | Save | | Score | Mod | Save |
|---|---|---|---|---|---|---|---|---|---|---|---|
| STR | 16 | +3 | +3 | DEX | 11 | +0 | +0 | CON | 14 | +2 | +4 |
| INT | 11 | +0 | +0 | WIS | 11 | +0 | +2 | CHA | 15 | +2 | +2 |

**Immunities** Frightened
**Gear** Greatsword, Heavy Crossbow, Plate Armor
**Senses** Passive Perception 10 · **Languages** Common plus one other language
**CR** 3 (XP 700; PB +2)

### Actions
- **Multiattack.** Two attacks, using Greatsword or Heavy Crossbow in any combination.
- **Greatsword.** *Melee Attack Roll:* +5, reach 5 ft. *Hit:* 10 (2d6 + 3) Slashing damage plus
  4 (1d8) Radiant damage.
- **Heavy Crossbow.** *Ranged Attack Roll:* +2, range 100/400 ft. *Hit:* 11 (2d10) Piercing
  damage plus 4 (1d8) Radiant damage.

### Reactions
- **Parry.** *Trigger:* The footsoldier is hit by a melee attack roll while holding a weapon.
  *Response:* The footsoldier adds 2 to its AC against that attack, possibly causing it to miss.

---

## Mercenary Scout

*Medium or Small Humanoid, Neutral* — base: **Scout Captain**

> Rebased on 24 October 2026 from the Scout (CR 1/2), which session 01 found far too weak.

**AC** 15 · **Initiative** +5 (15) · **HP** 66 (12d8 + 12) · **Speed** 30 ft., Climb 30 ft.

| | Score | Mod | Save | | Score | Mod | Save | | Score | Mod | Save |
|---|---|---|---|---|---|---|---|---|---|---|---|
| STR | 11 | +0 | +0 | DEX | 16 | +3 | +5 | CON | 12 | +1 | +1 |
| INT | 14 | +2 | +4 | WIS | 15 | +2 | +2 | CHA | 11 | +0 | +0 |

**Skills** Perception +6, Stealth +7, Survival +6
**Gear** Longbow, Shortsword, Studded Leather Armor
**Senses** Passive Perception 16 · **Languages** Common plus one other language
**CR** 3 (XP 700; PB +2)

### Actions
- **Multiattack.** Two attacks, using Shortsword or Longbow in any combination.
- **Shortsword.** *Melee Attack Roll:* +5, reach 5 ft. *Hit:* 6 (1d6 + 3) Piercing damage, plus
  10 (3d6) Piercing damage if the attack was made with Advantage.
- **Longbow.** *Ranged Attack Roll:* +5, range 150/600 ft. *Hit:* 7 (1d8 + 3) Piercing damage,
  plus 10 (3d6) Piercing damage if the attack was made with Advantage.

### Bonus Actions
- **Aim.** The scout has Advantage on the next attack roll it makes during the current turn.

### Reactions
- **Uncanny Dodge.** *Trigger:* The scout is hit by an attack roll. *Response:* The scout halves
  the damage (round down) it takes from that attack.

---

## Mercenary Captain

*Medium Humanoid, Neutral* — base: **Hobgoblin Captain** (type, senses, languages and alignment
changed; see above)

**AC** 17 · **Initiative** +4 (14) · **HP** 58 (9d8 + 18) · **Speed** 30 ft.

| | Score | Mod | Save | | Score | Mod | Save | | Score | Mod | Save |
|---|---|---|---|---|---|---|---|---|---|---|---|
| STR | 15 | +2 | +2 | DEX | 14 | +2 | +2 | CON | 14 | +2 | +2 |
| INT | 12 | +1 | +1 | WIS | 10 | +0 | +0 | CHA | 13 | +1 | +1 |

**Gear** Greatsword, Half Plate Armor, Longbow
**Senses** Passive Perception 10 · **Languages** Common
**CR** 3 (XP 700; PB +2)

### Traits
- **Aura of Authority.** While in a 10-foot Emanation originating from the captain, the captain
  and its allies have Advantage on attack rolls and saving throws, provided the captain doesn't
  have the Incapacitated condition.

### Actions
- **Multiattack.** Two attacks, using Greatsword or Longbow in any combination.
- **Greatsword.** *Melee Attack Roll:* +4, reach 5 ft. *Hit:* 9 (2d6 + 2) Slashing damage plus
  3 (1d6) Poison damage.
- **Longbow.** *Ranged Attack Roll:* +4, range 150/600 ft. *Hit:* 6 (1d8 + 2) Piercing damage
  plus 5 (2d4) Poison damage.

---

## Mercenary Champion

*Medium or Small Humanoid, Neutral* — base: **Gladiator**

**AC** 16 · **Initiative** +5 (15) · **HP** 112 (15d8 + 45) · **Speed** 30 ft.

| | Score | Mod | Save | | Score | Mod | Save | | Score | Mod | Save |
|---|---|---|---|---|---|---|---|---|---|---|---|
| STR | 18 | +4 | +7 | DEX | 15 | +2 | +5 | CON | 16 | +3 | +6 |
| INT | 10 | +0 | +0 | WIS | 12 | +1 | +4 | CHA | 15 | +2 | +2 |

**Skills** Athletics +10, Performance +5
**Gear** Shield, Spears (3), Studded Leather Armor
**Senses** Passive Perception 11 · **Languages** Common
**CR** 5 (XP 1,800; PB +3)

### Actions
- **Multiattack.** The champion makes three Spear attacks. It can replace one attack with a use of
  Shield Bash.
- **Spear.** *Melee or Ranged Attack Roll:* +7, reach 5 ft. or range 20/60 ft.
  *Hit:* 11 (2d6 + 4) Piercing damage.
- **Shield Bash.** *Strength Saving Throw:* DC 15, one creature within 5 feet that the champion
  can see. *Failure:* 9 (2d4 + 4) Bludgeoning damage. If the target is a Medium or smaller
  creature, it has the Prone condition.

### Reactions
- **Parry.** *Trigger:* The champion is hit by a melee attack roll while holding a weapon.
  *Response:* The champion adds 3 to its AC against that attack, possibly causing it to miss.

---

## Mercenary Mage

*Medium or Small Humanoid (Wizard), Neutral* — base: **Mage**

**AC** 15 · **Initiative** +2 (12) · **HP** 81 (18d8) · **Speed** 30 ft.

| | Score | Mod | Save | | Score | Mod | Save | | Score | Mod | Save |
|---|---|---|---|---|---|---|---|---|---|---|---|
| STR | 9 | −1 | −1 | DEX | 14 | +2 | +2 | CON | 11 | +0 | +0 |
| INT | 17 | +3 | +6 | WIS | 12 | +1 | +4 | CHA | 11 | +0 | +0 |

**Skills** Arcana +6, History +6, Perception +4
**Gear** Wand
**Senses** Passive Perception 14 · **Languages** Common plus three other languages
**CR** 6 (XP 2,300; PB +3)

### Actions
- **Multiattack.** The mage makes three Arcane Burst attacks.
- **Arcane Burst.** *Melee or Ranged Attack Roll:* +6, reach 5 ft. or range 120 ft.
  *Hit:* 16 (3d8 + 3) Force damage.
- **Spellcasting.** The mage casts one of the following spells, using Intelligence as the
  spellcasting ability (spell save DC 14):
  - **At Will:** *Detect Magic*, *Light*, *Mage Armor* (included in AC), *Mage Hand*,
    *Prestidigitation*
  - **2/Day Each:** *Fireball* (level 4 version), *Invisibility*
  - **1/Day Each:** *Cone of Cold*, *Fly*

### Bonus Actions
- **Misty Step (3/Day).** The mage casts *Misty Step*, using the same spellcasting ability as
  Spellcasting.

### Reactions
- **Protective Magic (3/Day).** The mage casts *Counterspell* or *Shield* in response to the
  spell's trigger, using the same spellcasting ability as Spellcasting.

---

## Mercenary Commander

*Medium or Small Humanoid, Neutral* — base: **Warrior Commander**

**AC** 18 · **Initiative** +9 (19) · **HP** 161 (19d8 + 76) · **Speed** 30 ft.

| | Score | Mod | Save | | Score | Mod | Save | | Score | Mod | Save |
|---|---|---|---|---|---|---|---|---|---|---|---|
| STR | 21 | +5 | +9 | DEX | 20 | +5 | +9 | CON | 18 | +4 | +8 |
| INT | 14 | +2 | +2 | WIS | 16 | +3 | +7 | CHA | 14 | +2 | +2 |

**Skills** Athletics +9, Insight +7, Perception +7
**Gear** Greatsword, Longbow, Plate Armor
**Senses** Passive Perception 17 · **Languages** Common plus one other language
**CR** 10 (XP 5,900; PB +4)

### Actions
- **Multiattack.** Three attacks, using Greatsword or Longbow in any combination.
- **Greatsword.** *Melee Attack Roll:* +9, reach 5 ft. *Hit:* 19 (4d6 + 5) Slashing damage. The
  commander also creates one of the following effects:
  - **Sap.** The target has Disadvantage on its next attack roll before the start of the
    commander's next turn.
  - **Maneuver.** One ally who can see or hear the commander can take a Reaction to move up to
    half the ally's Speed without provoking Opportunity Attacks.
- **Longbow.** *Ranged Attack Roll:* +9, range 150/600 ft. *Hit:* 18 (3d8 + 5) Piercing damage,
  and the target's Speed decreases by 10 feet until the end of the target's next turn.

### Bonus Actions
- **Tactical Charge.** The commander moves up to half its Speed straight toward an enemy it can
  see without provoking Opportunity Attacks.

### Reactions
- **Counterattack.** *Trigger:* The commander is hit by an attack roll. *Response:* The commander
  adds 4 to its AC against that attack, possibly causing it to miss. On a miss, the commander can
  make one Greatsword or Longbow attack against the attacker.

---

## Running them

**The company fights as a combined unit, and each rank has one job:**

| Rank | Job | The thing to remember |
| --- | --- | --- |
| **Deckhand** | The guns | Cannon crew. A Cannon takes three actions a shot (load, aim, fire), so one deckhand per gun fires every third round. AC 12 and 32 HP: the only rank that drops quickly, and each one down silences a gun. Side by side they get *Pack Tactics*; behind the guns they shoot heavy crossbows |
| **Footsoldier** | The wall | AC 18, *Parry* for 20 against one melee attacker, and immune to Frightened. About 14 damage a swing at melee or 100 ft. It holds a line or a doorway; spells that target DEX, INT or CHA saves get past it. At 700 XP each, a few footsoldiers are a fight, not a crowd |
| **Scout** | Eyes | Passive Perception 16 and a 600 ft. longbow. *Aim* (bonus action) → Advantage → +3d6: about 17 a hit from 150 ft., twice a turn. *Uncanny Dodge* and Climb 30 ft. let it survive and leave by a route the party can't follow. A scout who reports back is a better encounter than one who dies |
| **Captain** | The aura | *Aura of Authority* gives everyone within 10 ft Advantage on attacks **and** saves. With the footsoldiers inside it, the whole squad attacks at Advantage all fight. Kill or Incapacitate the captain to switch it off |
| **Champion** | The line | *Shield Bash* to Prone, then two more spears. Three champions can pin one character in a round |
| **Mage** | The artillery | Three Arcane Bursts a turn at 120 ft., *Fireball* twice a day, *Misty Step* away from anyone who reaches it, *Shield* or *Counterspell* on a reaction |
| **Commander** | The orchestrator | Every greatsword hit either *Saps* the target or lets an ally reposition for free. Buffs one ally at a time, where the captain buffs an area |

**The captain and the commander buff in different ways, on purpose.** The captain's buff is area
and passive: stand near it and you're better. The commander's is targeted and active: it moves
people and blunts the party's attacks one hit at a time. Put both in the same fight and the
captain's squad holds a position while the commander moves pieces around it.

---

## Where they're used

- **[Chapter 03 — The Broken Cart](../../../Story/chapters/03_the_road/enc_the_broken_cart.md):**
  Mercenary Mage, three Mercenary Champions, Mercenary Scout
- **[Chapter 06 — Greycove Harbour](../../../Story/chapters/06_greycove/enc_greycove_harbour.md)**,
  the one optional large fight: six ranks, with the survivor in the Mage's place and four Deckhands on the ship's four cannons. **Chapter 07 (The
  Survivor)**, a small band — not built yet. **[Chapter 08 — The Ambush](../../../Story/chapters/08_another_ambush/enc_the_ambush.md):**
  three Mercenary Scouts with Brigid. After session 01 the Footsoldier was rebased on the Knight and the
  Scout on the Scout Captain. Chapter 03 was played with the old CR 1/2 Scout; its encounter file
  is left as it was played.
