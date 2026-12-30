# Board Route Configuration Notes

The two reference board images mentioned in the master specification were not attached in the build environment.

To follow the requirement *"keep it configurable and clearly document the unresolved detail rather than inventing a rule"*, the entire board topology is isolated inside:

`app/src/main/java/com/chhari/game/board/BoardRouteConfig.kt`

## Current Default Topology (Classic 7×7 Punjabi Chhari Board)
- **Grid**: `7 × 7` (`col 0..6, row 0..6`)
- **Outer Loop**: 24 squares (`COUNTER_CLOCKWISE`, switchable to `CLOCKWISE` via `BoardRouteConfig.ROUTE_DIRECTION`)
- **Home Safe Squares (X-marked)**:
  - Yellow (Top): `(3, 0)`
  - Blue (Left): `(0, 3)`
  - Green (Right): `(6, 3)`
  - Red (Bottom): `(3, 6)`
- **Corner Safe Squares (X-marked)**: `(0, 0)`, `(0, 6)`, `(6, 6)`, `(6, 0)`
- **Player-Exclusive Inner Routes** (no player can enter another player's lane):
  - Yellow: `(3, 0) → (3, 1) → (3, 2) → CENTER_WIN (3, 3)`
  - Blue: `(0, 3) → (1, 3) → (2, 3) → CENTER_WIN (3, 3)`
  - Green: `(6, 3) → (5, 3) → (4, 3) → CENTER_WIN (3, 3)`
  - Red: `(3, 6) → (3, 5) → (3, 4) → CENTER_WIN (3, 3)`
- **Central Winning Box**: `CENTER_WIN` at `(3, 3)`

## Adjusting to Your Reference Images
Edit ONLY `BoardRouteConfig.kt`:
1. Update `ROUTE_DIRECTION` if arrows go clockwise.
2. Update `EXTRA_SAFE_OUTER_COORDS` to add/remove X-marked safe squares.
3. Update `INNER_ROUTE_COORDS_BY_PLAYER` or `OUTER_LOOP_COORDS_CCW` if your board uses a 5×5 grid or longer inner rings.

No game-engine or UI code needs to change.
