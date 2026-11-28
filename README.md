# OSRS Goals

A side panel for players of OSRS Goals, a private goal board a group of friends share. It shows your board's next
steps and the latest lines from your group's Feed, and sets off a short burst of fireworks at the top of the game view
when a friend reaches a milestone (a 99, a big drop or a finished goal).

With **Connect to OSRS Goals** on and your own plugin link pasted, the plugin reads your board and your group's Feed
from `osrs-in.burribo.com`, and sends your own game data there so your board fills itself. It sends only to that one
address, only for the account the link belongs to, and only the kinds you leave on under **What it sends**. It never
sends where you are, your HP or prayer, what you're fighting, chat, or anything about other players. Off, it contacts
nothing, and turning it on shares your IP address with that server.

Treat your link like a password: anyone holding it can read your board and the Feed and send as your account. Don't
share exported RuneLite profiles, and if a link gets out, press New links on your board to cancel it.

## Settings

- **Connect to OSRS Goals**: off by default. On, the plugin reads your board and the Feed, and sends what you choose.
- **OSRS Goals link**: your plugin link, from Connect RuneLite on your board. Paste it while logged in on that account;
  each account remembers its own.

**What it sends** (each on until you turn it off):

- **My levels, quests, diaries and tasks**: levels and XP, quests, diaries, combat achievements, slayer task and points,
  minigame points; at login, every hour and when you press Update in the panel.
- **My bank and gear**: your bank, seed vault and potion storage when you close them; gear, inventory, rune pouch and
  quiver at login, every hour and on Update. Each goes only when it changed, at most once a minute.
- **My collection log**: every item you've logged, when you open your collection log and press its own Search (the
  game then lists the whole log; another plugin's sync button that presses it counts too). The plugin never presses
  anything for you.
- **My kills, drops and best times**: kill counts and best times as RuneLite's Chat Commands plugin keeps them (from the
  chat, the Boss Kill Log and the Adventure Log; it's on unless you turned it off), at login, every hour, on Update and
  when you close those logs; and every drop, every hour.
- **My news as it happens**: level-ups, drops worth 1m or more, quests, diaries, pets and new log items, within seconds,
  for the Feed and fireworks. A new log item goes when the game's collection log notification (chat or popup) is on and
  the plugin can tell which item it is (one just dropped, one you hold or wear, or any tradeable item). A pet goes when
  the game names it: its untradeable loot notification, or the collection log line or popup.
- **My deaths, trades and GE offers** (off until you turn it on): deaths and what you lost (never who killed you; nothing in safe minigames and
  raids), trades (items only, never who with) and Grand Exchange offers, as they happen (an offer filling bit by bit at
  most once a minute; offers that finished while you were away when you log in).

**In game**:

- **Fireworks**: Off, Milestones (99s, big drops, finished goals; the default) or All (every friend's level-up). It
  shows as soon as the news arrives (news that lands together shares one burst). It waits while you're in combat, a
  raid, an instance or the Wilderness, then shows; news over ten minutes old is let go.
- **Chat line**: also put that news in your game chat (none when Fireworks is Off).

A slim strip above the chatbox shows the goal at the top of your board (the first one starred on the web), and a skill
step's bar moves with every XP drop. To show another goal, open it in the panel and tap its target; tap the top goal's
target to follow the top again. Tap the gold target, or right-click the strip and Clear, to hide the strip, and any
target to bring it back. Alt-drag the strip to move it.

The panel reads your board every minute; the round Update arrow sends your account and reads your board at once, so a
change you make on the web shows the moment you press it.

The Goals tab opens your top three goals (the ones starred on your board; drag a goal there on the web to bring it up)
under Top of your board. Every other goal is one line in its part, Skills, Quests, or Points and tasks: press it to
open it, and press its name to fold it again. A skill step shows how many actions are left, and what a step uses or
needs is counted against your bank (as of the last time you opened it) and your inventory. Those counts happen in your
game; nothing about them is sent. A goal with several steps you could do now has arrows: flip to the one you want, and
the panel and the strip follow it (kept in your RuneLite settings, never sent to OSRS Goals). For a quest or other
step that needs several items, the strip says how many are in your bank and names the first ones still missing.
