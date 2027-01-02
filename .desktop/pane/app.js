import { desktop } from "/pane.js";
import { CHAPTERS, ENCOUNTERS, ENDINGS, MECHANICS, PICTURES, REGIONS } from "./content.js";
import { bullets, released, table, unreleased } from "./docs.js";
import { fillIcons } from "./icons.js";

const VIEWS = { overview: "Overview", story: "Story", regions: "Regions", way: "On the way", play: "How it plays", pictures: "Pictures", numbers: "Numbers" };
const WORDS = "mod/src/main/resources/assets/wayfarer/lang/en_us.json";
const SPEAKERS = "mod/src/main/java/io/github/roman16/wayfarer/talk/Voice.java";
const DRAGON = ["circle", "dragon", "end", "fight", "flight", "hole", "lure", "memory", "nest", "reflection", "sight", "truth", "verdict", "visit", "voice", "walk"];
const DAY = 86_400_000;
const TALKERS = 12;

const view = document.getElementById("view");
const tabs = document.getElementById("tabs");
const lightbox = document.getElementById("lightbox");
const files = new Map();
const answers = new Map();
let shown = 0;
let album = [];

function el(tag, options = {}, ...children) {
  const { dataset, style, ...rest } = options;
  const element = Object.assign(document.createElement(tag), rest);
  Object.assign(element.dataset, dataset);
  if (style) element.setAttribute("style", style);
  element.append(...children.filter((child) => child !== null && child !== undefined));
  return element;
}

function count(number) {
  return new Intl.NumberFormat("en-US").format(number);
}

function text(path) {
  if (!files.has(path)) files.set(path, desktop.file(path).then((response) => (response.ok ? response.text() : Promise.reject(new Error(path)))));
  return files.get(path);
}

function asked(path) {
  if (!answers.has(path)) answers.set(path, desktop.project("GET", path));
  return answers.get(path);
}

function slot(icon) {
  return el("span", { className: "slot", dataset: { icon } });
}

function shot(name, names = [name]) {
  const button = el("button", { className: "shot", type: "button", ariaLabel: PICTURES[name] }, el("img", { alt: PICTURES[name], decoding: "async", loading: "lazy", src: `pictures/${name}.webp` }));
  button.addEventListener("click", () => opens(names, names.indexOf(name)));
  return button;
}

function shows(index) {
  shown = (index + album.length) % album.length;
  const picture = /** @type {HTMLImageElement} */ (document.getElementById("lightbox-picture"));
  picture.src = `pictures/${album[shown]}.webp`;
  picture.alt = PICTURES[album[shown]];
  document.getElementById("lightbox-title").textContent = PICTURES[album[shown]];
  for (const id of ["lightbox-before", "lightbox-after"]) document.getElementById(id).style.visibility = album.length > 1 ? "visible" : "hidden";
}

function opens(names, index) {
  album = names;
  shows(index);
  lightbox.showPopover();
}

function block(title, ...children) {
  return el("section", { className: "work-section" }, el("h3", { textContent: title }), ...children);
}

function figure(label, value, line) {
  return el("div", { className: "card stat" }, el("span", { className: "stat-label", textContent: label }), el("strong", { className: "stat-value", textContent: value }), line ? el("span", { className: "stat-line", textContent: line }) : null);
}

function facts(pairs) {
  return el("dl", { className: "facts" }, ...pairs.flatMap(([name, value]) => [el("dt", { textContent: name }), value instanceof Node ? el("dd", {}, value) : el("dd", { textContent: value })]));
}

function entry({ icon, picture, text: words, title }, names) {
  return el("article", { className: "entry" }, picture ? shot(picture, names) : null, el("h3", {}, icon ? slot(icon) : null, title), el("p", { textContent: words }));
}

function failed(what) {
  return el("p", { className: "problem", textContent: `Couldn't read ${what}.` });
}

async function part(holder, what, fill) {
  try {
    holder.replaceChildren(...[await fill()].flat());
  } catch {
    holder.replaceChildren(failed(what));
  }
  fillIcons(holder);
}

function later(what, fill) {
  const holder = el("div", {}, el("p", { className: "loading" }, el("span", { className: "spinner" })));
  void part(holder, what, fill);
  return holder;
}

async function spoken() {
  const lines = JSON.parse(await text(WORDS));
  const talk = Object.entries(lines).filter(([key]) => key.includes(".wayfarer.") && !/^(item|block|entity|key|subtitles|itemGroup|advancements)\./.test(key));
  const words = talk.reduce((total, [, line]) => total + line.split(/\s+/).length, 0);
  const by = new Map();
  for (const [key, line] of talk) {
    const who = key.split(".wayfarer.")[0];
    const name = DRAGON.includes(who) ? "dragon" : who;
    if (key.includes(".ask.") || !(name === "dragon" || lines[`voice.wayfarer.${name}`])) continue;
    by.set(name, (by.get(name) ?? 0) + line.split(/\s+/).length);
  }
  const talkers = [...by].map(([name, said]) => ({ name: name === "dragon" ? "The dragon" : lines[`voice.wayfarer.${name}`], said })).sort((one, other) => other.said - one.said);
  return { lines: talk.length, talkers, words };
}

async function tests(paths) {
  const sources = await Promise.all(paths.filter((path) => path.endsWith("Tests.java")).map(text));
  return sources.reduce((total, source) => total + source.split("@GameTest(").length - 1, 0);
}

function when(at) {
  const days = Math.floor((Date.now() - new Date(at).getTime()) / DAY);
  return days < 1 ? new Date(at).toLocaleTimeString("de-AT", { hour: "2-digit", minute: "2-digit" }) : new Date(at).toLocaleDateString("de-AT", { day: "2-digit", month: "2-digit", year: "numeric" });
}

function copies(command) {
  const button = el("button", { className: "button small", type: "button" }, el("span", { className: "mono", textContent: command }));
  button.addEventListener("click", () => {
    void navigator.clipboard.writeText(command).then(() => {
      button.firstElementChild.textContent = "Copied";
      setTimeout(() => (button.firstElementChild.textContent = command), 1200);
    });
  });
  return button;
}

function overview() {
  return [
    el("section", { className: "opening" }, shot("castle-day", ["castle-day", "last-fire", "beams"]), el("h1", { className: "subject", textContent: "Wayfarer" }),
      el("p", { textContent: "A medieval story on one big island in Minecraft, for one to four players and about twelve hours. At night beams of light stand on the horizon, and under each lies a piece of a dragon's eye. You choose where to walk." })),
    later("the texts", async () => {
      const told = await spoken();
      return el("div", { className: "cards" }, figure("Story", "12 h", "4 endings"), figure("Regions", String(REGIONS.length), "a shard and a people in each"), figure("On the way", "24", "side quests, enemies and finds"), figure("Spoken", `${count(Math.round(told.words / 1000))}k words`, `${count(told.lines)} lines`));
    }),
    el("div", { className: "pair" },
      block("Where it stands", later("CHANGELOG.md", async () => {
        const changelog = await text("CHANGELOG.md");
        const [version, date] = released(changelog);
        const waiting = unreleased(changelog).length;
        return facts([["Published", `${version}, ${date.split("-").reverse().join(".")}`], ["Waiting", waiting ? `${waiting} changes for the next version` : "Nothing"], ["Your friends", waiting ? "Still play the published version" : "Have the newest version"]]);
      }), el("p", { className: "caption", textContent: "Play what is here" }), el("div", { className: "chips" }, copies("just play"), copies("just play shipped"))),
      block("Latest work", later("the commits", async () => {
        const { commits } = await asked("/commits");
        return el("ul", { className: "list compact commits" }, ...commits.slice(0, 6).map((commit) => el("li", {}, el("span", { className: "list-text" }, commit.subject.replace(/^\w+(\([^)]*\))?!?: /, "").replace(/^./, (first) => first.toUpperCase()), el("small", { textContent: `${when(commit.at)}, ${count(commit.files)} files` })))));
      }))),
    block("Worth seeing first", el("div", { className: "shots" }, ...["burned-dragon", "coast-village", "jungle-temple", "mountains-library", "last-fire", "last-riding"].map((name, _, names) => el("figure", {}, shot(name, names), el("figcaption", { textContent: PICTURES[name] }))))),
  ];
}

function story() {
  const names = [...CHAPTERS, ...ENDINGS].map((chapter) => chapter.picture);
  return [
    block("From the first evening to the last", el("ol", { className: "chapters" }, ...CHAPTERS.map((chapter) => el("li", {}, shot(chapter.picture, names), el("div", { className: "entry" }, el("span", { className: "caption", textContent: chapter.when }), el("h3", { textContent: chapter.title }), el("p", { textContent: chapter.text })))))),
    block("Four endings", el("div", { className: "shots" }, ...ENDINGS.map((ending) => entry(ending, names)))),
    block("Long before", later("design/story.md", async () => facts(table(await text("design/story.md"), "### S11 The names and the past").map((row) => [row.When, row.What])))),
  ];
}

function regions() {
  return REGIONS.map((region) => el("section", { className: "work-section region" }, el("h3", {}, el("span", { className: `dot tone-${region.hue}`, style: region.hue === "white" ? "" : `--tone: var(--fill-${region.hue}); --fill: var(--fill-${region.hue})` }), region.name),
    el("div", { className: "pair" }, el("div", { className: "entry" }, shot(region.pictures[0], region.pictures), el("div", { className: "thumbs" }, ...region.pictures.slice(1).map((name) => shot(name, region.pictures)))),
      el("div", { className: "entry" }, el("p", { textContent: region.sentence }), facts([["Beam", region.beam], ["You meet", region.meets], ["The way", region.way], ["The price", region.price], ["You gain", region.gift]])))));
}

function encounter(row, { name, pictures }) {
  const names = Object.values(pictures);
  const picture = pictures[row[name]];
  const rest = Object.entries(row).filter(([key, value]) => key !== name && value);
  return el("article", { className: "entry" }, picture ? shot(picture, names) : null, el("h3", { textContent: row[name] }), facts(rest));
}

function way() {
  return Object.entries(ENCOUNTERS).map(([title, kind]) => block(title, later("design/encounters.md", async () => el("div", { className: "pair" }, ...table(await text("design/encounters.md"), kind.heading).map((row) => encounter(row, kind))))));
}

function play() {
  const names = MECHANICS.map((mechanic) => mechanic.picture);
  return [
    block("What you do", el("div", { className: "shots" }, ...MECHANICS.map((mechanic) => entry(mechanic, names)))),
    block("What each shard gives you", facts(REGIONS.map((region) => [region.name, region.gift]))),
    block("Worth trying yourself", later("the playtest list", async () => facts(table(await text(".agents/skills/playtest/SKILL.md"), "## Hand the user a checklist").map((row) => [row.Area, row.Check])))),
  ];
}

function pictures() {
  const names = Object.keys(PICTURES);
  return [el("div", { className: "shots" }, ...names.map((name) => el("figure", {}, shot(name, names), el("figcaption", { textContent: PICTURES[name] }))))];
}

function numbers() {
  const chart = el("time-chart");
  return [
    later("the numbers", async () => {
      const [{ paths }, history, code, told] = await Promise.all([asked("/paths"), asked("/stats/history"), asked("/stats/code"), spoken()]);
      const checks = await tests(paths);
      const voices = (await text(SPEAKERS)).match(/^ {4}[A-Z_]+\(0x/gm).length;
      const java = code.languages.find((language) => language.name === "Java");
      customElements.whenDefined("time-chart").then(() => {
        const made = new Map(history.periods.day.map((day) => [new Date(day.start).toDateString(), day.commits]));
        const points = [];
        for (const day = new Date(new Date(history.first).toDateString()); day <= new Date(); day.setDate(day.getDate() + 1)) {
          points.push({ at: day.getTime(), values: { commits: made.get(day.toDateString()) ?? 0 } });
        }
        const total = (from, to) => points.slice(from, to + 1).reduce((sum, point) => sum + point.values.commits, 0);
        const day = (index) => new Date(points[index].at).toLocaleDateString("de-AT", { day: "2-digit", month: "2-digit" });
        /** @type {any} */ (chart).spec = {
          axis: (value) => String(value),
          end: new Date().setHours(24, 0, 0, 0),
          kind: "bars",
          label: "Commits a day",
          layers: [{ color: "var(--fill-blue)", name: "commits" }],
          point: (index) => ({ label: day(index), value: `${points[index].values.commits}` }),
          points,
          rest: () => ({ label: `${day(0)} - ${day(points.length - 1)}`, value: String(history.commits) }),
          span: (from, to) => ({ label: `${day(from)} - ${day(to)}`, value: String(total(from, to)) }),
          whole: true,
        };
      });
      return el("div", { className: "cards" }, figure("Commits", count(history.commits), `on ${history.activeDays} days`), figure("Java", `${count(Math.round(java.code / 1000))}k lines`, `in ${count(java.files)} files`), figure("Spoken", `${count(Math.round(told.words / 1000))}k words`, `${Math.round(told.words / 200)} min to read`),
        figure("People and voices", String(voices), "each with a colour"), figure("Tests", count(checks), "play the game by themselves"), figure("Mods", String(paths.filter((path) => /^pack\/mods\/.+\.pw\.toml$/.test(path)).length), "beside its own"), figure("Pictures", String(Object.keys(PICTURES).length), "in this tab"), figure("Textures", String(paths.filter((path) => /textures\/.+\.png$/.test(path)).length), "drawn for it"));
    }),
    block("Commits a day", chart),
    block("Who talks most", later("the texts", async () => {
      const { talkers } = await spoken();
      const most = talkers[0].said;
      return el("div", { className: "talkers" }, ...talkers.slice(0, TALKERS).flatMap(({ name, said }) => [el("span", { textContent: name }), el("span", { className: "meter" }, el("span", { style: `width: ${(said / most) * 100}%` })), el("span", { className: "faint", textContent: `${count(said)} words` })]));
    })),
    block("What is in the pack", later("design/mods.md", async () => facts(table(await text("design/mods.md"), "### M1 What is in the pack").map((row) => [row.Group, row.Mods])))),
    block("What is new in the next version", later("CHANGELOG.md", async () => el("ul", {}, ...bullets(await text("CHANGELOG.md"), "### Added").map((line) => el("li", { textContent: line.replaceAll("`", "") }))))),
  ];
}

const DRAW = { numbers, overview, pictures, play, regions, story, way };

function draw() {
  const name = location.hash.slice(1) in VIEWS ? location.hash.slice(1) : "overview";
  for (const tab of tabs.children) tab.setAttribute("aria-selected", String(/** @type {HTMLElement} */ (tab).dataset.view === name));
  tabs.querySelector("[aria-selected=true]").scrollIntoView({ block: "nearest", inline: "center" });
  view.replaceChildren(...DRAW[name]());
  fillIcons(view);
  scrollTo(0, 0);
}

for (const [name, label] of Object.entries(VIEWS)) {
  const tab = el("button", { dataset: { view: name }, role: "tab", textContent: label, type: "button" });
  tab.addEventListener("click", () => {
    history.replaceState(null, "", `#${name}`);
    draw();
  });
  tabs.append(tab);
}

document.getElementById("lightbox-before").addEventListener("click", () => shows(shown - 1));
document.getElementById("lightbox-after").addEventListener("click", () => shows(shown + 1));
document.addEventListener("keydown", (event) => {
  if (!lightbox.matches(":popover-open")) return;
  if (event.key === "ArrowLeft") shows(shown - 1);
  if (event.key === "ArrowRight") shows(shown + 1);
});
fillIcons(lightbox);

desktop.on("changed", ({ folders }) => {
  if (!folders.some((folder) => /^(design|mod|pack|\.agents|)($|\/)/.test(folder))) return;
  files.clear();
  answers.clear();
});

await desktop.ready();
draw();
