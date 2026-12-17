#!/usr/bin/env bash
# Proves cookery on a real 26.3 server with the arbor agent and arbor's scripted client (join_bot.py).
#
#   JAVA_HOME=<jdk 25> MC_SERVER_JAR=<official server.jar> ARBOR_REPO=<arbor checkout> \
#     ARBOR_SERVER_DIR=<empty folder with the accepted eula.txt> scripts/run-cookery-test.sh
#
# Run 1 (with the mod): a recipes file with a good food, a duplicating food (3 foods from 1 bowl) and two bad lines.
#   The bad lines are skipped and logged, the duplicating one is warned about and still loaded. The game has the recipes
#   (recipe give). A vanilla crafter block crafts the Test Stew from wheat + bowl (the game's own crafting, shaped recipe),
#   the crafted stack has the food, consumable and use_remainder components. ArborBot (survival) eats it by the plain
#   use-item packet: the Speed effect applies, a bowl is left, no stew is left (1 bowl in, 1 bowl out: no duplication).
#   Then 2 stews are given with /cookery give; eating one leaves 1 stew and exactly 1 bowl (the remainder of a stack).
#   /cookery list, info and give are run by a player, a non-operator cannot give. save, stop (the stack of 1 stew stays).
# Run 2 (the mod REMOVED, same world): the stew is still a valid paper with the food components; ArborBot eats it with no
#   mod loaded and gets the second bowl. The game's own messages about the missing recipe pack are the only complaints.
# Loopback only (127.0.0.1), offline mode; the server is stopped by its own PID every time.
# Not covered: a vanilla CLIENT eating it (see arbor's scripts/client-steps-food.sh, the same components) and a crash (kill -9).
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
: "${JAVA_HOME:?set JAVA_HOME to a JDK 25}"
: "${MC_SERVER_JAR:?set MC_SERVER_JAR to the official server jar}"
: "${ARBOR_SERVER_DIR:?set ARBOR_SERVER_DIR to the test server folder}"
if [ -z "${ARBOR_REPO:-}" ]; then ARBOR_REPO="$HERE/../arbor"; [ -d "$ARBOR_REPO" ] || ARBOR_REPO="$HERE/../mc-arbor"; fi
ARBOR_REPO="$(cd "$ARBOR_REPO" && pwd)"
DIR="$ARBOR_SERVER_DIR"
PORT="${ARBOR_PORT:-25746}"
source "$ARBOR_REPO/scripts/test-server-lib.sh"

arbor_port_free "$PORT" || { echo "port $PORT is in use; set ARBOR_PORT" >&2; exit 1; }
arbor_prepare_dir "$DIR" "$PORT" 1
rm -f "$DIR"/mods/*.jar
cp "$HERE/build/libs/cookery.jar" "$DIR/mods/"
mkdir -p "$DIR/config/cookery"
cat > "$DIR/config/cookery/recipes.properties" <<'RECIPES'
# test file
test_stew = name=Test Stew; pattern=W/B; W=wheat; B=bowl; nutrition=6; saturation=7.2; alwaysEdible=true; afterEatItem=bowl; effect=speed,30,0
broken line without an equals sign
test_wide = name=Wide; pattern=XXXX; X=stick
test_dup = name=Dup; pattern=B/W; W=wheat; B=bowl; afterEatItem=bowl; count=3
test_typo = name=Typo; pattern=Q; Q=whaet
RECIPES
export ARBOR_AGENT="$ARBOR_REPO/build/jars/arbor-agent.jar"
BOT="$ARBOR_REPO/scripts/join_bot.py"
bot() { # name seconds "command": the bot joins, runs one command, leaves (output printed and kept)
  python3 -I "$BOT" "$PORT" "$1" "$(bot_stay "$2")" "--run=$3" > "bot-$1.log" 2>&1 || true
  echo "## $1: /$3"; cat "bot-$1.log"; sleep 5
}
c() { echo "$*" >&3; }
cue() { echo "## cue: $*"; c "tellraw ArborBot \"arbor-cue $*\""; }
count_of() { # item: how many ArborBot carries (clear with a limit of 0 only counts), printed
  local n0 out
  n0=$(wc -l < "$LOG")
  c "clear ArborBot $1 0"
  sleep 3
  out=$(tail -n +$((n0 + 1)) "$LOG" | grep -oE 'Found [0-9]+ matching item' | head -1 | grep -oE '[0-9]+' || true)
  echo "${out:-0}"
}
want_count() { # item expected what
  local got; got=$(count_of "$1")
  [ "$got" = "$2" ] || { echo "wanted $2 x $1 on ArborBot ($3), found $got" >&2; exit 1; }
  echo "proof: $3 ($2 x $1)"
}
cd "$DIR"
on_exit() { # a failed run: keep the logs in ARBOR_FAIL_DIR (if set), then stop the server and WAIT, so nothing writes while the folder is deleted
  local rc=$?
  trap - EXIT
  if [ "$rc" != 0 ]; then
    for f in bot*.log; do [ -f "$f" ] && { echo "---- $f (end)"; grep -v 'chat component' "$f" | tail -40; }; done >&2
    if [ -n "${ARBOR_FAIL_DIR:-}" ]; then mkdir -p "$ARBOR_FAIL_DIR" && cp -- *.log "$ARBOR_FAIL_DIR/" || true; fi
  fi
  local server="$PID"
  arbor_cleanup
  [ -z "$server" ] || wait "$server" 2>/dev/null || true
  exit "$rc"
}
trap on_exit EXIT

echo "---- run 1: with the mod"
start_server console.log
wait_for 'loaded: /cookery' 60
wait_for 'Done (' 240
expect 'recipes.properties line 3: expected .* no .=. .line skipped.' console.log "a line without '=' is skipped and logged with its number"
expect 'recipes.properties line 4: the pattern needs|recipes.properties line 4: pattern rows must be .* \(line skipped\)' console.log "a too wide pattern is skipped and logged"
expect 'recipes.properties line 5: test_dup: one craft makes 3 and eating them returns 3 x minecraft:bowl, but the craft uses 1' console.log "the duplicating food is warned about"
expect 'loaded: /cookery, 3 foods, 2 bad lines skipped' console.log "the good lines load, the bad ones do not stop the server"
expect 'recipes of cookery: 2 in data pack arbor/cookery' console.log "the recipes are in the mod's data pack"
# an ingredient that does not exist: Arbor leaves that one recipe out and says so; the game loads every other recipe and the stew below still crafts
expect "recipe cookery:test_typo of mod cookery left out: ingredient minecraft:whaet is not a game item" console.log "Arbor names the recipe with the mistyped item and leaves it out"
if grep -E "Couldn't (parse|load).*cookery|Parsing error.*cookery" console.log; then echo "the game failed to load a recipe" >&2; exit 1; fi

python3 -I "$BOT" "$PORT" ArborBot "$(bot_stay 300)" --events > bot-events.log 2>&1 &
BOTPID=$!
wait_for 'ArborBot joined the game' 60
c "difficulty peaceful"
c "gamemode survival ArborBot"
c "clear ArborBot"
c "recipe give ArborBot cookery:test_stew"
wait_for 'Unlocked 1 recipe' 30
echo "proof: the game knows the recipe cookery:test_stew"

# the game's own crafter crafts it: wheat in slot 0, bowl in slot 3 (the 1 x 2 shape), the result lands in a chest above
c "forceload add 0 0"
c "setblock 0 100 0 minecraft:crafter[orientation=up_north]"
c "setblock 0 101 0 minecraft:chest"
c "item replace block 0 100 0 container.0 with minecraft:wheat"
c "item replace block 0 100 0 container.3 with minecraft:bowl"
for _ in $(seq 1 15); do
  c "setblock 0 99 0 minecraft:air"; sleep 1
  c "setblock 0 99 0 minecraft:redstone_block"; sleep 2
  c "data get block 0 101 0 Items"; sleep 1
  grep -qE 'has the following block data: .*cookery:test_stew' console.log && break
done
wait_for 'has the following block data: .*cookery:test_stew' 10
grep -E 'has the following block data: .*cookery:test_stew' console.log | tail -1 > crafted.line
expect 'id: "minecraft:paper"' crafted.line "the crafted stew's stand-in"
expect '"minecraft:item_name": "Test Stew"' crafted.line "the crafted stew's name"
expect 'minecraft:food' crafted.line "the crafted stew is food"
expect 'minecraft:consumable' crafted.line "the crafted stew is consumable"
expect 'minecraft:use_remainder' crafted.line "the crafted stew has a use remainder"
echo "proof: the game's crafter made the stew from the recipe"

# eat the crafted stew: it is in the selected hotbar slot 0
c "item replace entity ArborBot hotbar.0 from block 0 101 0 container.0"
sleep 2
want_count minecraft:paper 1 "the crafted stew is in the bot's hand"
want_count minecraft:bowl 0 "no bowl yet"
cue use
sleep 5
want_count minecraft:paper 0 "the stew is eaten"
want_count minecraft:bowl 1 "one bowl is left (1 bowl crafted in, 1 bowl out, nothing duplicated)"
c "data get entity ArborBot active_effects"
wait_for 'ArborBot has the following entity data: .*minecraft:speed' 30
echo "proof: eating gave Speed"

# a stack of 2: eating one leaves 1 stew and exactly 1 bowl
c "clear ArborBot minecraft:bowl"
sleep 2
c "cookery give ArborBot test_stew 2"
sleep 3
want_count minecraft:paper 2 "/cookery give hands out 2"
cue use
sleep 5
want_count minecraft:paper 1 "eating one of a stack of 2 leaves 1"
want_count minecraft:bowl 1 "and exactly one bowl"
cue leave
wait "$BOTPID" 2>/dev/null || true
sleep 3

bot ArborBot 9 "cookery list"
expect 'got reply: .*test_stew: Test Stew \(6 hunger\)' bot-ArborBot.log "list names the food"
expect 'got reply: .*3 foods' bot-ArborBot.log "list counts the foods"
bot ArborBot 9 "cookery info test_stew"
expect 'got reply: .*\[W\]' bot-ArborBot.log "info draws the grid"
expect 'got reply: .*Leaves behind: bowl' bot-ArborBot.log "info names the remainder"
expect 'got reply: .*Effect: speed 1 for 30 s' bot-ArborBot.log "info names the effect"
bot ArborBot 9 "cookery info nothing"
expect 'got reply: .*No food called nothing' bot-ArborBot.log "an unknown food is refused"
bot ArborBot 9 "cookery give ArborBot test_stew"
expect 'got reply: .*command\.unknown\.(argument|command)' bot-ArborBot.log "a non-operator cannot give"
c "save-all flush"
sleep 3
stop_server
if grep -E 'threw|Exception' console.log; then echo "an error is in the server log" >&2; exit 1; fi

echo "---- run 2: the mod is removed, same world"
rm -f "$DIR"/mods/*.jar
start_server console2.log
wait_for 'Done (' 240
python3 -I "$BOT" "$PORT" ArborBot "$(bot_stay 120)" --events > bot-events.log 2>&1 &
BOTPID=$!
wait_for 'ArborBot joined the game' 60
sleep 3
want_count minecraft:paper 1 "the stew survived the mod's removal"
c "data get entity ArborBot Inventory"
wait_for 'ArborBot has the following entity data: .*minecraft:food' 30
echo "proof: the stew still carries the food component"
cue use
sleep 5
want_count minecraft:paper 0 "the stew is eaten with no mod loaded"
want_count minecraft:bowl 2 "its bowl came back (2 bowls in all, from 2 stews: nothing lost, nothing duplicated)"
cue leave
wait "$BOTPID" 2>/dev/null || true
stop_server
# the plain game's own, known complaints about the removed recipe pack are allowed; anything else is not
if grep -E 'threw|Exception' console2.log | grep -vE 'Missing data pack|unrecognized recipe'; then echo "an error is in the server log" >&2; exit 1; fi
grep -E 'Missing data pack|unrecognized recipe' console2.log | head -5 || true
trap - EXIT
