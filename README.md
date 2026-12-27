# ⚠️ MOD CONTAINS FLASHING LIGHTS ⚠️
It has flashing and glitching effects. Don't use it if you have photosensitive epilepsy, and warn your viewers.

# stream-chaos

!MOD CONTAINS FLASHING LIGHTS!

This is a Minecraft mod for streamers. It lets your chat cause events. And chaos. Stream chaos. Will and eventually get updates and more features, making you and your chat will have lots of fun with this mod.


A Fabric mod for Minecraft 26.4.1, 26.3, 26.2, 26.1.2 and 1.21.11. Your live chat votes on what happens to you.

## Download
| Minecraft | Stream Chaos | You also need |
|---|---|---|
| 26.4.1 | [Download](https://github.com/bobbyboy3004/stream-chaos/releases/latest/download/stream-chaos-mc26.4.1.jar) | [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.4.1) |
| 26.3 | [Download](https://github.com/bobbyboy3004/stream-chaos/releases/latest/download/stream-chaos-mc26.3.jar) | [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.3) |
| 26.2 | [Download](https://github.com/bobbyboy3004/stream-chaos/releases/latest/download/stream-chaos-mc26.2.jar) | [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.2) |
| 26.1.2 | [Download](https://github.com/bobbyboy3004/stream-chaos/releases/latest/download/stream-chaos-mc26.1.2.jar) | [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.1.2) |
| 1.21.11 | [Download](https://github.com/bobbyboy3004/stream-chaos/releases/latest/download/stream-chaos-mc1.21.11.jar) | [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=1.21.11) |

## Use it
1. Pick the jar with your Minecraft version in its name, like `stream-chaos-mc26.4.1`. Put it in your `mods` folder with the Fabric API for the same version. Only use one Stream Chaos jar at a time.
2. Go to **Options > Stream...**, pick your platform and type your username.
3. Join a world and go live. Viewers type the number next to the event they want. The numbers are random every time.

Not live yet? Turn on **Test mode**, or use **Events... > Try**.

## Take Control
If this event wins, chat plays for 45 seconds. Your WASD, Space and mouse look are locked. You keep everything else, like attacking, your inventory and Esc.

Viewers type `w`, `a`, `s`, `d`, `jump`, `walk forwards`, `go left`, `look up`, `turn around` and so on. "Left" means walk left, "look left" means turn left. The newest command wins. If you press **Try** while you aren't live, pretend viewers play.

The smaller fifth number is **Random**. If it wins, a light runs over the 4 events and stops on one.

## Secret events
There are 10 of them and nobody votes for them. While you are live, STOP has a 10% chance every minute, and so does one of the other nine. You get an order. Disobey, and everything turns red until you mine 100 blocks. Quitting the world doesn't end it, but **Stop all** does. Change the chance in **Options > Stream... > Chaos...**

## Flashing lights
The yellow lightning sign is always on screen while the mod is running. The mod has flashing and glitching effects, so please also warn viewers in your stream title. You can turn off single events in **Events...**

## Super chaos
After a vote there is a 40% chance that your screen goes black and super chaos begins: 5 rounds where every event is much worse. Change the chance in **Options > Stream... > Chaos...**

## Big donations
| Donation | What happens |
|---|---|
| $10 or more | The card shows in the middle of your screen for 5 seconds first |
| $100 or more | They pick one of 4 events by typing its number. It hits as hard as in super chaos |
| $500 or more | Donate Chaos: for 2 minutes, any event they type in chat happens, on the hardest level |

The mod knows it's them by their name, so the name on the donation has to match their chat name. If they say nothing, the mod picks.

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
Push to GitHub and the **build** action makes and tests a jar for every version. To build one yourself, run `gradlew build -Pmc=26.4.1` with Java 25. The jar lands in `build/26.4.1/libs`.

Code that differs between Minecraft versions is in `src/mc...`, and `versions` says which version uses what.

## License
Made by bobbyboy3004, coded with AI. Free to use and stream, but please don't reupload it. See [LICENSE](LICENSE).
