# Synthetic Consciousness V3

A small creature that lives by Igor Aleksander's five axioms, in a world built to test whether each axiom is really doing any work.

![The world as it is, and the world in the agent's head](screenshot.png)

On the left is the world. On the right is the world as the agent believes it to be, drawn only from its own mind. The agent steers by the picture on the right.

It is one Java file with no dependencies.

## The claim

Aleksander treated consciousness as an engineering problem and set out five things a conscious agent must have: presence, imagination, attention, planning and emotion. This program implements all five and tests each one. **It is conscious in that sense: it meets a working version of each axiom, and you can check.**

It makes no claim about inner experience, and nothing here could settle that question.

## Two rules

It is easy to write a program with five modules named after the axioms that would behave just the same without them. Two rules guard against that.

1. **The mind is sealed.** The `Mind` class never touches the `World` class. It receives only what the agent's eye and skin report, relative to its own body, plus hunger, pain and taste. It is never told where it is.
2. **The body acts only through the mind.** There is no second controller. The scores in the window are the ones the decision was made with.

Every axiom has an off switch. If switching one off makes no difference, that axiom is decoration.

## Quick start

You need Java 17 or later.

```bash
java SyntheticConsciousnessV3.java                  # open the window
java SyntheticConsciousnessV3.java test             # one test per axiom, switched on and off
java SyntheticConsciousnessV3.java experiment       # lifetimes in 100 random worlds
```

Both text modes take a number: `test 1000`, or `experiment 300`. The second took nearly ten minutes on a two-core machine.

In the window, try unticking **presence** while the agent is running. The map in its head vanishes, and it is left with only what it can sense at that moment.

## The world

The agent lives in six rooms joined by doorways.

- **Food** grows on bushes. Berries are a snack and melons are a meal. A bush takes time to regrow, and after a few crops it withers and another sprouts somewhere else.
- **A threat** wanders the rooms. Sometimes it is hunting and will chase what it sees. Sometimes it is drowsy and harmless. The agent isn't told which.
- **The eye is narrow.** It sees one 3x3 patch at a time, in any of 24 positions, and walls block the view. Touch covers the cells next to the body.
- **The legs slip** on 5% of steps, and nothing reports it.

## The five axioms

| Axiom | What it does here | When switched off |
|---|---|---|
| **1 Presence** | Builds a map from the senses and works out its own place on it. It notices slips by comparing what it sees with what it remembers. | Only the present instant exists |
| **2 Imagination** | Walks the map in its head without moving. Pictures where the threat may have gone, and rehearses each plan against it. | Knows only moves it has already made and what is in view |
| **3 Attention** | Chooses where to point the eye: at the unknown, the out of date, the way ahead, or the threat. | The eye sweeps round in a fixed order |
| **4 Planning** | Weighs imagined futures against each other, including a longer, safer way to the same goal. | The strongest feeling takes the nearest thing that answers it |
| **5 Emotion** | Hunger, fear and curiosity change what is worth doing. Fear rises when the threat closes in and fades when it doesn't. | Feelings are frozen at fixed values |

## Results

### One test for each axiom

Each test is a staged situation, turned and mirrored at random. The figures are the percentage passed over 1,000 runs.

| Test | All axioms on | That axiom off |
|---|---|---|
| **Presence:** goes back to food it can no longer see | 100% | 2% |
| **Imagination:** takes a passage it has never walked | 98% | 0% |
| **Attention:** keeps its eye on a moving threat | 97% | 0% |
| **Planning:** picks the better meal, not the nearest | 100% | 0% |
| **Emotion:** same scene, different mood, different choice | 96% | 0% |

The `test` command also shows how each test fares with the *other* axioms switched off. They lean on each other: without presence, for example, all the other tests suffer.

### Lifetimes

These are 300 random worlds that were not used while building or tuning the agent. A life ends at 3,000 steps.

| Switched off | Survived | Mean lifetime | Difference (std error) | Attacks per 1,000 steps |
|---|---|---|---|---|
| **Nothing** | **91%** | **2,841** | | **3.9** |
| Presence | 0% | 121 | -2,719 (34) | 11.4 |
| Imagination | 3% | 353 | -2,487 (48) | 12.9 |
| Planning | 0% | 378 | -2,463 (38) | 12.6 |
| Emotion | 19% | 1,422 | -1,419 (65) | 8.6 |
| Attention | 80% | 2,671 | -170 (55) | 6.0 |

Smaller parts, switched off one at a time:

| Switched off | Survived | Mean lifetime | Difference (std error) | Attacks per 1,000 steps |
|---|---|---|---|---|
| Noticing its own slips | 41% | 1,996 | -845 (69) | 5.9 |
| Hunger | 48% | 2,118 | -722 (71) | 6.3 |
| Curiosity | 91% | 2,819 | -22 (49) | 4.0 |
| Fear | 92% | 2,845 | +5 (45) | 5.6 |
| Picturing the unseen threat | 90% | 2,842 | +2 (43) | 6.0 |

To repeat both tables, run `experiment 300`.

## What the results don't show

- **Fear and curiosity don't lengthen life by themselves** in this world. When a feeling is switched off it is frozen at the best fixed value found in a small search, not at zero, so it faces a strong opponent. Live fear does cut attacks by about 30%.
- **Picturing the unseen threat** also cuts attacks, by about a third, without lengthening life.
- **Attention has the smallest effect on survival** of the five axioms, though a clear one.
- **The mind needs these axioms; the task may not.** A different design might survive just as well. The question here is what a mind built from the axioms does.
- **Some knowledge is built in:** how the threat chases, that it backs off after striking, and roughly how long food takes to regrow. The agent also has a sense of compass direction. It learns the map and how filling each food is.
- **The settings were tuned by hand** on a separate set of worlds.
- **This is not Aleksander's hardware.** His own systems used weightless neural networks. This one uses maps, search and simple rules.

## Reading the window

- **Yellow line:** the route it has chosen
- **Red haze:** where it thinks the threat may be
- **Faded cells:** places it hasn't seen lately
- **Filled and hollow bushes:** ripe and bare. On the right, this is how the agent last saw them, so it can be wrong.
- **Pale square on the left:** where the eye is pointing
- **Attention grid:** how interesting each eye position is, with the chosen one outlined
- **Planning table:** the best options it is weighing, with the chosen one in yellow

## Background

- Aleksander, I. and Dunmall, B. (2003). *Axioms and Tests for the Presence of Minimal Consciousness in Agents.* Journal of Consciousness Studies, 10(4-5), 7-18.
- Aleksander, I. (1996). *Impossible Minds: My Neurons, My Consciousness.* Imperial College Press.
- Aleksander, I. (2005). *The World in My Mind, My Mind in the World.* Imprint Academic.

This follows [SyntheticConsciousness-V2](https://github.com/RDMachinery/SyntheticConsciousness-V2), which first used switches to test the axioms, in a simple corridor.

## Credits

Mario Gianota, with code written by Claude (Anthropic).

## Licence

MIT
