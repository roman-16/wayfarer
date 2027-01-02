# Travel

How a player finds their way across the island, and what a trip is made of.

## Settled

### T1 Beams at night

- Over every open shard stands a beam of light that reaches the sky (`story.md`, S2). It shows only while it is night, from any distance and with every graphics setting. Each has a colour of its own: the forest's is green, the desert's blue, the coast's violet, the jungle's yellow, the mountains' orange. Red is kept for the burned town and white for the snow.
- Rain hides the beams. The first night of a world is always clear.
- By day there is no beam. The player has seen where it stood, against a hill or a river, and walks by what they remember.
- **A trip:** in the evening the team pitches its tent on a hill, sees the beams and picks one; in the morning it walks. From one beam to the next is about 10 to 20 minutes on foot, so most trips include a night, and with it another look.
- **How it is drawn:** Distant Horizons draws the beam as a glowing box through its interface for other mods. Past about 1,500 blocks the haze swallows it, so a farther one is drawn closer in the same direction and as large as it would look; without the shader on Low that is about 800 blocks. Seen in the game at 1,000 to 14,000 blocks, with the shader on High and without it on Low.
- **Edge cases:** a night slept through shows no beams; near hills hide them, so a valley shows fewer than a hilltop, but a mountain farther off than the drawn beam stands behind it; when a shard is done its beam goes out for every player at once; the desert's beam walks with the worm (`regions.md`, R2).

**Why:** A light that is always there would be walked at in a straight line. One that has to be remembered makes the player look at the country, drift, and find things.

### T2 The compass keeps a direction

- At night the player looks at a beam and right-clicks with a compass in hand. Its needle takes the beam's colour and from then on points in that direction, by day too.
- It keeps a direction, not a place: after a detour the player comes out to one side, and sets it anew the next night.
- Each player sets their own.
- People in villages know what lies around them and say so when asked (T10).
- **Edge cases:** a click with no beam in sight, by day, in the rain or between walls, changes nothing and says so; a new click replaces the old direction; when the beam goes out the needle turns red again and points to where the game began, as an unset compass does; the worm walks away from the direction set, and the next night shows where to.

**Why:** Being lost for a whole day is no fun, and a marker on the goal is no wandering. A remembered direction helps and leaves the finding to the player.

### T3 A beam marks a region

- Around every shard lies a region about 2,048 blocks wide, large enough that a rough direction reaches it.
- The land says where it begins: around the worm, collapsed dunes, bones and trembling ground.
- The shard cannot simply be picked up. What the player needs is found in the region, from its people, its ruins and by trying. There is a way the region teaches, and any other that works counts as well. The one exception is the coast, where the shard lies open and the people stand in the way (`regions.md`, R3).
- **Edge cases:** a player who strays into a region without having seen its beam can do everything in it, except in the burned town and at the castle (`regions.md`, R7 and R8); one who leaves in the middle finds it as they left it.

**Why:** Arriving is the start of something and not the end of a walk.

### T4 What is met on the way

- On a trip the team meets about three things, one of each kind (`encounters.md`):

  | Kind | In the game | What it is |
  |---|---|---|
  | Side quest | 8 | People and a decision |
  | Strong enemy | 8 | A fight of its own, and a special weapon |
  | Find | 8 | A few lines and an item, and a secret about the dragon |

- Every one gives something that lasts.
- One of the finds is a place where the void has been (`story.md`, S19).
- They have no fixed place. The game gives the next one the team has not met to a place the player is walking towards: a village, a tower, a ruin. The beam that counts is the one their compass keeps, and without one the nearest. While a player walks away from it, nothing is given. None repeats, and none is missed for having gone the other way.
- **Edge cases:** once given to a place it stays there, whether the team stops, walks past or comes back days later; two players far apart are given two different ones; when all are given, the places keep what they hold by themselves.

**Why:** Twenty-four good things that are all met beat a hundred that are the same, and a story that comes to where the player goes never has to send them anywhere.

### T5 What happens by itself

- Some things happen anywhere and again and again, and turn out differently each time: the dragon flies over, and the team had better hide, until they know whose voice they hear (`story.md`, S13); riders take a prisoner along; a stranger sits by a fire and passes on a rumour.

**Why:** They are built once and keep the empty stretches from being the same twice.

### T6 A shard changes how the land is crossed

- Every shard that is taken gives something for the road:

  | Shard | What it gives |
  |---|---|
  | Forest | Seeing in the dark, as if carrying a Digger's lamp |
  | Desert | Running without getting hungry |
  | Coast | Breathing under water |
  | Jungle | Swinging across gorges, with a rope that holds on every tree and every rock |
  | Mountains | Gliding: jump again in the air and hold it |
  | Snow | Sliding: sneak while running on snow or ice |
  | Burned town | The call: a small bell that brings friends to the player's fire, or the player back to their last one, once a day |
  | Castle | One night in which the player steers the dragon over the island and sees it through its eye, with everything they have changed. The dark horizon follows it (T18) |

- The forest's gift begins once the shard is out of the mine, so the way up stays dark, and the desert's once the worm sleeps.
- **Sliding.** Sneaking while running on snow or ice, the player sits down and slides. Downhill they get faster and faster, across a frozen lake they go on for a long time, and over an edge they fly off, and can glide from there. Standing up brakes. Whoever has the snow's shard no longer sinks into deep snow either, and the cold cannot hurt them.
- **The rope** comes from a child at the temple, one for each player. Holding right-click throws it at whatever the player looks at, up to 32 blocks away, and it holds as long as the button is held. The player swings, jump pulls them up, sneak lets them down, and whoever lets go flies on at the speed they had. Pulled all the way up below the edge of a rock, a roof or a treetop, the player climbs onto it. Until the shard is won it holds only on the wooden rings of the temple.

  ```text
  <Child> It only holds here. My uncle tried it at home. He's fine now.
  ```

- **Edge cases of the rope:** it catches on blocks and never on the sky, on water or on creatures; it catches whoever is falling, and whoever lets go at the wrong moment falls as after any jump; when the block it holds on is broken, or the player is hurt so badly that they die, sits down on something or leaves the game, it comes loose; whoever loses theirs gets another from the child; a shard left behind leaves a rope that holds only in the temple; friends see each other's ropes.
- **Gliding** works anywhere once the shard is taken. The player presses jump again in the air and holds it, and the cloak spreads. They float forward calmly, about four blocks for every block they sink, and steer by looking; let go, they drop. It never climbs, needs no item, and landing from a glide does not hurt. High in the mountains the gusts carry a glider off course.
- **Edge cases of gliding:** it starts from any jump, fall or swing on the rope with more than a block and a half of air below; it ends in water, on the ground, against a wall, on a horse and with vanilla's elytra worn, which works as it always does; whoever lets go too high falls as after any fall; a shard left behind teaches nobody to glide; friends see each other's cloaks spread.
- **The call** is a small bell made of what is left of the big one, one for each player. Rung beside a burning campfire, it asks every friend, from any distance, whether they come. Rung away from a fire, it brings the player back to their last one after five seconds of standing still. Then it stays silent until the next morning, for each player on their own.

  ```text
  Ansel is calling. Come?
  1  I'm coming.
  2  Not now.
  ```

- **Edge cases of the call:** whoever moves or is hurt in the five seconds stays where they are, and the bell is not used up; a fire that has gone out still brings its player back beside it, as after dying (T7); a friend's "Not now" costs nobody anything; a shard left behind leaves no bell.
- **Edge cases:** no region needs another shard's gift, since any order must work; a gift belongs to the whole team, whoever took the shard; a shard left behind gives nothing; a friend who is called chooses whether to come.

**Why:** The sixth trip is another experience than the first because the player moves differently, and two worlds played in different orders differ too. A tool learned in the temple does the same everywhere afterwards, and a rope that needs something real to hold on makes the player look at trees and rocks.

### T7 The last campfire

- Who dies wakes at the last campfire they lit or sat down at. What they carried lies where they fell.
- **Edge cases:** a fire that is out or gone still counts, and the player wakes beside where it burned; with no fire yet, the fire the game began at; each player has their own; what a dead player carried never vanishes.

**Why:** A lost fight costs about a day's walk and never the whole trip, and it makes lighting a fire in the evening matter.

### T8 The first trip

The trip to whichever beam a player walks to first. It passes when a player stops somewhere because they want to, not because they have to.

- **The beginning.** Evening, on a hill, by a burning campfire with the dying Wayfarer beside it (`story.md`, S1), with a compass, a backpack, a tent and its mallet, an iron sword, a shield, bread and two campfires. At dusk five beams rise in different directions (`world.md`, W5): a green one over a forest, a blue one over a desert, a violet one over the sea, a yellow one over a jungle and an orange one in the mountains. Two lines on the screen say so and name the compass. He speaks of eight lights: the other three rise later, one each after three, five and seven shards.
  - No monster appears within 48 blocks of that fire during the first night, so whoever listens is left alone. Whoever walks off into the dark meets them as always.
  - The first evening begins when the first player joins. Who joins later stands beside a friend, or at the first fire when no friend is in the overworld, and gets the same things once.
- **The stranger** sits by the player's fire during the first night, once he has buried the Wayfarer, and warns of the bridge. The player asks who stands there, asks for another way, or says goodnight.
  - He is gone in the morning. Attacked, he runs.
- **What stands on the way** goes up one after another, the first about 500 blocks from the start and the others spread evenly over the rest, out of sight ahead of a player who walks towards the beam: the tower, the bridge, the grave.
  - Nothing is built where players live, where something else stands, in water or on a steep slope; the game then looks again farther on.
- **The deserter** hides in a tower, and three riders come over the hill looking for him. The question they ask stands until somebody answers.
  - *No.* They leave. He gives his horse and tells what the riders want with the shards.
  - *He's up in the tower.* They pay 8 emeralds and take him and his horse.
  - *(Draw your sword.)* They fight. Won, he thanks the player as after a no. Hitting a rider at any time is the same answer.
  - Who walks past finds him waiting. If he dies, he stays dead. Who has betrayed him and then kills the riders gets no thanks. His horse cannot be ridden before he gives it. Riders who lose their enemy go back to the tower.
- **The knight** stands on a bridge whose signal fire shows from afar, and waits until somebody near him draws a sword or an axe. A wide swing is answered by stepping back, a blow from above by stepping aside, a thrust by raising the shield, which staggers him. He leaves his longsword, whose full swing hits every enemy in front.
  - Without a river the stream is dug with the bridge. He has more health the more players come. Who flees sends him back to his place, where he heals. Who swims is let past, and cannot hurt him from the water. An arrow only hurts him after one of his own blows.
- **The grave** lies on a rise off the path, under a dead tree with a lantern: a Wayfarer's last page, and a dragon scale that keeps fire off whoever holds it in the other hand.
- **The dragon** flies over once, by day, over open country. The animals run, then it is heard, then seen. Seen from above, a player gets a trail of fire to run out of; under a tree or a roof it flies past.
  - Staying in the fire kills. On its flights the fire takes no block, built or grown. Only a town that has grown too big burns down, and the bell melts when the player asks for it (`regions.md`, R7).
- **The forest** begins with old lamps in the trees, about 1,000 blocks around the beam. In it stand the old woman's hut and the mine's entrance, above the Diggers' town (`regions.md`, R1). Taking the shard puts the beam out for everyone and turns the compass back.
- **With friends** everyone near hears the same talk, the first answer counts for all, and the horse, the longsword, the scale and the shard exist once.
- **Leaving the game in the middle** of any of this and coming back finds it as it was: who is asked is asked again, and the riders still fight. The knight goes back to his place as from someone who fled, and a dragon that had not passed yet comes another time.

**Why:** Everything here rests on the walk being fun, and only a played walk can say so.

### T11 The second trip

The tower, the bridge and the grave exist once and lie on the way to the first beam, so the second walk has three things of its own. What was missed on the first walk still comes on the second.

- **The travelling players** have put up a stage, a wagon and benches full of people. By day they send the player away until sunset. In the evening their dragon has a fever, and the player plays it: mask on, up the steps, and three times they pick what the dragon does. The audience claps or boos, and either way the player keeps the mask.
  - Friends near the stage are the second knight, the tower and the horse.
  - Who walks off in the middle is asked again the next evening. The play is played once, and there is one mask.
- **The dragon mask** takes the helmet's place. A right-click with an empty hand roars, and monsters near the player run away for five seconds. It works once a minute.
- **The old wolf** follows from the morning after the first shard on, always a little closer, and comes at night. It bites only from behind and hesitates when it is faced, close enough to be hit. Its fang is a dagger that hits as fast as the player can click.
  - Who runs is let go, and it comes again the next day. It does not follow into the desert. The more players, the more health.
- **The raven** sits in an abandoned hut, says its sentence and comes along. It caws when an enemy is near.
  - It cannot die, and there is only one. It finds the player again after any distance, and it does not come into the worm.
- **The voice** walks along by now (`story.md`, S14).

  ```text
  <The Wayfarer> Somebody's walking behind you. On four feet.
  ```

- **Leaving the game in the middle** finds the play not yet played, the wolf where it was and the raven at the player's side.

**Why:** A second walk that repeats the first would show that the island is a corridor. Something funny, something that hunts and something that stays each change the walk in another way, and all three have to do with the dragon.

### T12 The third trip

Three things of its own again. What was missed on the walks before still comes.

- **The horse that never sleeps** stands on a hill at night and looks at the player. Whoever walks up to it finds it gone and standing farther on. It belonged to the dying Wayfarer and looks for him, and it follows whoever has understood that to where he died, or to a fire laid like his. There it lies down for a night. In the morning the player lets it go or asks it to come along, and then has the fastest horse on the island. Its blanket wears his sign, eight stones in a ring and a ninth outside, and small stones can be made from cobblestone, so a fire like his can be laid anywhere. The voice says it never had a horse.
- **The drowned king** stands in a river at night and pulls the player in with a chain. In the water he is strong, and on land he can hardly walk, so the player has to win the tug of war and get him ashore. Who stands still is reeled in, and who runs away from the river drags him out of it; there he lies helpless for a few seconds, while in the water most blows glance off. A raised shield turns the hook aside. His harpoon pulls enemies close.
- **The meadow with the missing piece.** In an open meadow a round piece of ground is gone, cut clean, with half a tree at its edge. No birds and no wind are heard there, and nobody says a word about it. The player keeps half a stone, and whoever carries it walks without a sound.

**Why:** The coast lies farthest from the start of the first five regions, so a horse comes at the right time, and a king who fights in water belongs on a walk to the sea. The meadow is known at once to who has been in the forest, and is only strange to who has not.

### T13 The fourth trip

Three things of its own again. What was missed on the walks before still comes.

- **The house in the dark forest** is a riders' house between black trees, with light in its windows. Children from the burned town are locked in the cellar, and at night the player gets them out: quietly past the guards, through the cellar window, or with the sword. Upstairs lies the book that names who works for the riders, and fetching it too is riskier. A rider's coat stays, in which riders let the player walk past.

  ```text
  <Child> Are you one of them? You're not walking like one of them.
  ```

- **The book names the stranger** of the first evening, who has told the riders about the player since then. Whoever has read it meets him once more at a fire on the way and can confront him: let him go, or make him tell the riders what the player wants from now on: that they walked into the sea, that they are dead, or that they keep sheep. Whoever leaves the book where it is never finds out.

  ```text
  Hill, two fires. One dead, one new. Goes towards the light. Paid: 8.
  <Stranger> They'd have found you anyway. This way at least one of us had supper.
  ```

- **The archer in the treetops** shoots before she is seen. Every shot tells where she sits, and the player runs from trunk to trunk until they are close, where she is quickly beaten. She waits only where there are trees. Twice she leaps to another tree when somebody gets to her, and the third time she comes down and fights with a short sword. Her bow shoots farther the longer it is drawn, through several enemies.
- **The child's drawing** hangs on the last standing wall of a burned house: a dragon above the fire, and everybody in front of it, holding hands. A music box stays, and animals and monsters are calm while it plays, for half a minute, until one of them is hit.

  ```text
  It roared three times. Then we were all outside.
  ```

- **The guards.** One walks around the house, one stands before the door, one sits at the table and one sleeps upstairs. They hear who runs, hardly who walks and never who sneaks, and see less at night and behind their backs. The first time one notices something he calls and listens, and only then the whole house comes. Whoever runs far enough is let go, and the guards go back to their places.
- **The children** follow the player who freed them, sneak when they sneak and sit down when the guards come. Away from the house they give the coat and run home.
- **The coat** lets its wearer past every rider, those at the tower too, until they draw a sword on one: whoever sees it attacks.
- **Edge cases:** if the player who leads the children dies, leaves the game or walks far away, the children wait in the cellar again; if every guard is dead they are free as soon as they are outside; the book can be read where it lies or taken along, and both count; the stranger's question can be put off to another evening, and he is met only by those who have read; the archer is healed and back in her first tree for whoever ran away or left the game; the coat, the bow and the music box exist once.

**Why:** So far every strong enemy came to the player, and this one has to be reached. It is the first time that being quiet decides something, and who has seen what riders do to children meets their captain in the temple differently (`regions.md`, R4). The drawing belongs to the children of the same town. A man who was kind on the first evening and sold the player for it makes the riders reach back to the very beginning.

### T14 The fifth trip

Three things of its own again. What was missed on the walks before still comes.

- **The old friend** is an old Wayfarer who knew the dead man of the first evening. He has lost his fire and no longer sees the lights, and he would like to see them once more. The player lights his cold fire for him, he counts the beams that still stand, and they walk until it gets light. On the way he tells six small stories, asks how the dead man died, and twice the voice gives itself away a little. At dawn the dead man's real name, Wend, and his old cloak stay.

  ```text
  <Old friend> He never made a joke. Not once in thirty years.
  <The Wayfarer> I'd never say that. I mean...
  ```

- **The name** gives the player something to ask the voice about at the fire. It has never mentioned a name by itself.

  ```text
  1  What's your name?
  <The Wayfarer> ... You go first.
  ```

- **The old cloak** lets whoever wears it or holds it sleep at any burning campfire, without a bed and without a tent, and the night passes for the whole team.
- **The stone giant** lies by the way as an overgrown ruin with a chest in it. When the chest is opened, the ruin stands up. It is slow, and its blows break walls. From the ground a sword only scratches it, so the player climbs what is still standing, where it comes close and can be hit, and steps aside before the blow. Whoever lands on its back holds on for a few seconds and hits its neck until it shakes them off; the rope helps. Its hammer stays, which throws everything around the enemy it hits back.
- **The old agreement** is a weathered stone in the grass with a claw mark as its signature: *No more than a hundred chimneys. Then it leaves us in peace.* A seal stays, for which villages trust the player and ask a quarter less.
- **Edge cases:** by day the old friend asks the player to come back at night; whoever puts him off, walks far away, dies or leaves the game finds him by his fire again the next evening, and he goes on with the stories he has not told; nobody sleeps in the cloak by day or with monsters near, and whoever sleeps wakes when the fire goes out; the giant cannot be hurt in its sleep, an arrow does half of what a sword does, and it has more health the more players come; whoever runs far enough is let go, it lies down again and heals, and what it broke stays broken; the cloak, the hammer and the seal exist once.

**Why:** The truth about the voice comes in the burned town, whose beam rises after five shards, so the strongest hint belongs on the walk before it. The giant is the first enemy as big as a house and the first the player wakes up themselves. Who has read the agreement knows what the mayor's chimneys mean, when they meet him on the walk after this one (`encounters.md`, E1).

### T15 The sixth trip

Three things of its own again. What was missed on the walks before still comes.

- **The village that wants to grow.** Its mayor counts his chimneys and is proud of them. The player helps three times, and each time the village has grown: they bring stone, and the next morning the wall stands; they bring a merchant on the road his donkey back, and there is a market; they lay the last stone of a tower. The people build at night, and whoever stays up watches them. Each time the player can talk him out of it instead, and who has read the old agreement can ask how many chimneys there are. Every house has eight, of which one smokes, so that it looks like more: 64 at first, then 80, then 96, and with the tower 104.

  ```text
  <Mayor> Ninety-six! Isn't it wonderful?
  ```

  - *Helped to the end:* in the third night after the tower stands the dragon comes. It roars three times, everybody runs outside, and the village burns. Nobody dies, only the chimneys are left standing, and the people live in tents before the wall. Afterwards the voice asks a question it should have no reason to ask.

    ```text
    <The Wayfarer> Did everybody get out?
    1  Everybody.
    <The Wayfarer> Good. ... What luck, I mean.
    ```

  - *Talked out of it:* the village stays as it is and happy, and the mayor counts the cats. Even the finished tower comes down again if he is talked out of it before the third night, and he plants a tree in its place.
  - *Asked for:* once the player knows whose voice it is, they can ask the dragon to spare the village. It can guard no second town, but fifty chimneys it can overlook, and it waits three nights. In that time the player can still talk the mayor into taking his tower down. If the village has burned already, it answers for that. This belongs to the burned town (`regions.md`, R7), where the player learns whose voice it is.

    ```text
    <The dragon> One I can guard, and that's taken. But I can overlook fifty chimneys.
    ```

  - The player keeps a small house there, a little outside, with one chimney, which nobody else wants. It has four beds and a fire, and it is still there when the village has burned.
- **The king of the boars** is as big as a cart and digs up the village's fields. He paws the ground and then charges in a straight line; whoever stands before a tree or a rock and jumps aside at the last moment gets his tusks stuck in it, and only then does a blade do more than slide off his bristles. The old lance that sticks in his back hits hardest at a gallop. The morning after his death the field grows again.
- **The tip of the knife** lies in the water trough of an abandoned smithy, beside the diary of the smith who made the knife for the dragon's eye. The broken tip stays and hurts the dragon more than any weapon.

  ```text
  It let us come very close. I think it trusted us.
  ```

- **Edge cases:** stone may be brought in several trips and by everyone; a donkey that is lost waits where she ran to; a lost last stone is replaced, and any other block in the gap counts too; half helped, the village waits as it is; whoever sleeps near the village in the third night is woken by the first roar, and whoever is far away hears that something roared three times and finds it burned; nothing happens to the mayor, the merchant and the villagers; in a team the first answer counts and anyone can lay the stone; the boar lets go of whoever runs far enough, goes back to the field and heals, and has more health the more players come; the lance and the tip exist once.

**Why:** Who has read that there was an agreement now reads how it ended, right before the truth about the voice can come. A village that changes with every visit shows the player what they have done, and it asks them in small, friendly steps the question the lord of the castle has answered for himself. After a giant that is climbed, a fight about the right moment is something new.

### T16 The seventh trip

Three things of its own again. What was missed on the walks before still comes.

- **The man who counts** counts the houses of his village every morning. Today one is missing, and nobody but him remembers it. The doors along its one street are numbered from 1 to 12, and there is no 7: in its place is a hole, cut clean (`story.md`, S19), with half a garden bench at its edge. He is beginning to forget too and no longer knows his sister's name. The player finds it, half of it on the bench and the whole of it in his old lists, and says it to him. Once the player knows whose voice it is, the dragon speaks of such a hole for the first time, here or at the meadow's (T12), and is afraid.

  ```text
  <Man> Eleven. Yesterday there were twelve. My sister lived in the twelfth.
  ```

  His list stays with whoever believes him, and from then on it writes itself: everybody the player has met, where they live now and how far it is, and a line through whoever nobody else remembers.

- **The two sisters** fight as one: one blocks, the other strikes, and when one falls, the other becomes faster. They hold an old toll gate at the road and wait until somebody draws a weapon. They are beaten by being separated: whoever cuts the rope in the gateway drops the portcullis between them for a few breaths, and a door, a river or friends do too. The younger says so herself: "And hands off the rope." Neither dies. Whoever is beaten sits down and grumbles, and at the end they hand over their blades themselves. Two short blades stay, one for each hand, and with them the player fights as the two did: one catches a blow, and a strike right after it hits three times as hard. They leave no hand free for a shield.
- **The empty nest** lies high up on a rock: old eggshells as big as barrels, in which nothing has hatched for a long time. Four are closed and cold, one is open from the inside. On the rock are claw marks, each a little higher than the one before, as parents mark a child's height on a door frame. Whoever it was, it was the last one. A bowl of eggshell stays, whose soup never runs out.

**Why:** The walk may lie before the truth or after it, and each of the three reads differently on either side: the missing house is a riddle or something the dragon fears, and the nest is a find or somebody's. The fever and the stone circle come on the last walk, where the dragon surely walks along as itself and hears how the child breathes, and where the empty ninth place stands right before the ninth beam. After seven trips the player knows many people all over the island, so a list of them is worth most now.

- **Edge cases:** who does not believe the man can come back to him on any other morning, and a wrong name costs nothing; the sisters let go of whoever runs far enough, go back to their gate, raise the portcullis and heal, and have more health the more players come; creative players are left alone; the list, the blades and the bowl exist once; a person on the list who has moved is found where they live now.

### T17 The last trip

Two things of its own, since the last strong enemy waits for the very end (`encounters.md`, E2). What was missed on the walks before still comes.

- **The fever.** A child is ill, and the healer lives a day's walk away from the beam the player is walking to. They carry it on their back and hear it breathe at their ear. Running and being hit make the breath faster, standing by water or sitting at a fire calms it. The dragon hears it better than they do and helps. The child is so feverish that it hears the dragon too, the only one besides the player who ever does.

  ```text
  <The dragon> Slower. ... Yes. Like that.
  <Child> Who's talking?
  ```

  The healer teaches the player the recipe of a strong remedy. If nobody carries the child, its mother does. Then the player finds the house empty and later meets them both at the healer's: the child lives and no longer hears well, and there is no remedy.

  ```text
  <Mother> Three days. I had to keep putting it down.
  ```

- **The stone circle** is eight tall stones with an empty ninth place in the middle. At night the stones glow faintly in the colours of the beams, and those of the shards that are done are dark. In the empty place the needle of the compass turns in circles: it points at whoever stands there. Nobody explains it. A piece of glass stays that shows the beams in the rain too.

  ```text
  <The dragon> Where are you standing? ... Say nothing. I know that place.
  ```

- **How it goes:** the mother turns the needle of the player's compass towards the healer, and when they stray the child says so and turns it again. Walking is fine and running is not for long: when the breath goes too fast the child slips off their back and has to sit for a while, sooner by a fire or water. Sneaking and right-clicking the ground sets it down at any time. The remedy is mixed from honey, glow berries and a dandelion, and only by whoever has been shown how.
- **Edge cases:** the child waits for as long as nobody has said no. Whoever sets it down, dies or leaves the game finds it sitting where it was, and it gets no worse; a friend can carry on. Whoever rings the small bell takes the child along. Whoever says no finds the house empty the next day and both at the healer's three days later.

**Why:** On the last walk the dragon surely walks along as itself, so it can hear how the child breathes and know the circle. Somebody who hears it too makes it real for a moment for somebody else. The needle has led the player all game, and the one time it cannot lead them on they remember when their own beam rises (`story.md`, S3).

### T18 The dark horizon

- Between the last shard and the last fire (`story.md`, S17) no beam stands, for the first time. Nothing calls the player anywhere, and they can go on for as many nights as they like.
- **The reflection.** In the first still lake they come to at night they see themselves, and a beam of light stands over their reflection. Above them there is nothing. Then they move, and it does not.
  - It climbs out with their face, their clothes and what they hold in their hand, a little paler, and water drips off it. Its beam has the colours of the player's own (`story.md`, S3). It can be walked away from, and then it goes back into the water.
  - **Every way of hitting it works once.** After a blow with a sword it parries every sword, after an arrow every arrow. A jump, an axe, a push into the water, a special weapon, even a snowball is another way. After five of them it is beaten. What it has been hit with it uses itself from then on.
  - It sinks back into the lake, the water is only water again, and a shield lies at the shore.
- **Edge cases:** everybody in a team meets their own, and only its player can hurt it; the shield exists once; who dies wakes at their last campfire, and it waits in the next still lake; a lake counts from a pond five steps wide and two blocks deep on, and neither a river, the sea nor ice does; whoever walks away from it has a minute of peace before the next one; who lights the last fire first meets it after "Not yet" and after every ending but the one in which they are gone.

**Why:** The player sees the truth in the water before anybody says it, and understands it an hour later at the fire. An enemy that learns whatever it is hit with turns all the weapons of the journey into one question, and asks for what the player has never done instead of what they do best.

### T10 Asking the way

- Any villager knows what lies around them. Sneaking and right-clicking one asks, and a plain right-click trades as always. The first time a player comes near one, a line on the screen says so.
- The player asks one of three things:

  ```text
  1  What's worth seeing around here?
  2  What's over there, where my needle points?
  3  Which way is the big town?
  4  Never mind.
  ```

  - *Around here:* the nearest thing on the way the team has not been to yet, in one sentence that makes curious, with the direction and how long it takes on foot.
  - *Where the needle points:* what people say about the land under that beam. Villagers do not see the light (`story.md`, S3), they only know the country.
  - *The big town:* its direction and how far it is.

  ```text
  <Villager> There's a bridge with a knight on it. He's been standing there longer than the bridge.
  <Villager> North-east. Ten minutes, if you don't stop. You'll stop.
  ```

- While they say it they turn that way, and green sparks fly off in that direction. Whoever wants can have the needle set to it, until they set it anew at night or arrive.
- **Edge cases:** where nothing new is near, they say so and offer the big town; a child is not allowed past the well, and someone in a green robe has never been further than the next tree; who sleeps does not answer; in a team everyone near hears it, and the first answer counts; the people of the story are asked by talking to them, as always.

**Why:** A player who has lost the way or the wish to go on gets a reason to walk in some direction, from a person and in words. Nothing on the screen points anywhere unless they have asked for it (`vision.md`, V2).

## Open

None.
