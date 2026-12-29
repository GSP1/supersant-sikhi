# The heroes: what is agreed, what is left

The pictures in `art-src/`, `drawable-nodpi/` and `tv/img/` named `veer_*` and `noor_*` are the **old** designs. They are switched
off and must not come back: the boy's topknot and hair show outside his dastaar, and the girl has a men's nok dastaar.

## Agreed look

- 3D animated film style. Royal blue hero suit, kesri sash and cape, steel kara, and a big kesri S on the chest for SuperSant.
- The S sits on a round dhal with a gold rim and four studs. It is deliberately not Superman's diamond, which is a trademark.
- **Boy (Veer):** kesri nok dastaar. Smooth top with no topknot outside it, no hair showing, and **his ears under the dastaar**.
- **Girl (Noor):** small, low, round gol dastaar in navy with a soft curved front edge. No nok, no hair showing.
- Bibi Ji stays as she is.

## Drafts so far (in the Canva account)

| Picture | Media id | State |
| --- | --- | --- |
| Girl, hands on hips | MAHfIAKfAAo | Small round dastaar and new suit. Waiting for approval |
| Boy, hands on hips | MAHfHzZg_F8 | Suit and smooth top done. **Ears still show: redo** |
| Boy, thinking / happy / shrug | MAHfIFSViqQ | Same: ears still show, redo |
| Girl, thinking / happy / shrug | none | Not started |

## Bringing them back

1. Export the final pictures and cut them out with `tools/art/cutout.py`, using the names
   `veer_` and `noor_` + `idle`, `happy`, `think`, `oops`.
2. Set `HEROES` to `true` in `ui/Kit.kt`. That brings them back on the home, turn and ending screens.
   The question screen and the TV page were redrawn as a quiz-show stage without them; the best place for them there is the
   box on the left, when an answer is revealed.
3. Run the tests and look at `app/build/shots` and `app/build/tv`.
