# stream-chaos
This is a Minecraft mod for streamers. It lets your chat cause events. And chaos. Stream chaos. Will and eventually get updates and more features, making you and your chat will have lots of fun with this mod.


A Fabric mod for Minecraft 1.21.11. Your live chat votes on what happens to you.

## Use it
1. Put the mod jar and Fabric API in your `mods` folder.
2. Go to **Options > Stream...**, pick your platform and type your username.
3. Join a world and go live. Viewers type 1, 2, 3 or 4.

Not live yet? Turn on **Test mode**, or use **Events... > Try**.

## Take Control
If this event wins, chat plays for 45 seconds. Your WASD, Space and mouse look are locked. You keep everything else, like attacking, your inventory and Esc.

Viewers type `w`, `a`, `s`, `d`, `jump`, `walk forwards`, `go left`, `look up`, `turn around` and so on. "Left" means walk left, "look left" means turn left. The newest command wins. If you press **Try** while you aren't live, pretend viewers play.

## Platforms
| Platform | What you need |
|---|---|
| Twitch | Username. Live status is checked through decapi.me |
| YouTube | @handle |
| Kick | Username. If Kick blocks the lookup, open `https://kick.com/api/v2/channels/YOURNAME` in your browser, find `"chatroom":{"id":` and enter that number as the username. Then set Voting to Always while you stream |
| TikTok | Username and a free key from eulerstream.com. Copy the key, then press **Key** to paste it |

YouTube, Kick and TikTok have no official username-only chat feed, so an update on their side can break them.

## Donations and follows
Cards pop up in a corner with the username, the amount and the message. Set them up in **Options > Stream... > Alerts...**

The cheapest donation stays 20 seconds. $5 stays 30 seconds, $20 stays 1 minute, $100 stays 2 minutes and $500 or more stays 5 minutes. Follows stay 8 seconds.

| Works by itself | Needs your Streamlabs key |
|---|---|
| Twitch bits and subs, YouTube Super Chats and members, Kick subs and Kicks, TikTok gifts and follows | Tip page donations, Twitch follows, YouTube subscribers |

Kick follows only show when Kick sends the follower's name. Find the key on streamlabs.com under Settings > API Settings > API Tokens > Your Socket API Token. Keep it secret.

## Good to know
- The mod is off on servers. It works in singleplayer and in worlds you open to friends. If you join a friend's LAN world, only screen events happen.
- Letter Chunk, TNT and creepers really destroy blocks. Use a copy of any world you care about, or turn those events off.
- "Where Is My Block?" keeps your items in a file in the world folder and gives them back after 30 seconds, even after a crash.

## Build
Push to GitHub and the **build** action makes the jar, or run `gradlew build` with Java 25. The jar lands in `build/libs`.
