function cells(row) {
  return row.trim().replace(/^\||\|$/g, "").split("|").map((cell) => cell.trim());
}

export function plain(text) {
  return text
    .replaceAll(/\s*\((?:see )?(?:`[^`]+`|[A-Z]\d+)(?:[,;] ?(?:`[^`]+`|[A-Z]\d+)| and (?:`[^`]+`|[A-Z]\d+))*\)/g, "")
    .replaceAll(/[`*]/g, "")
    .trim();
}

export function section(markdown, heading) {
  const start = markdown.indexOf(heading);
  if (start < 0) return "";
  const end = markdown.slice(start + heading.length).search(/\n#{2,3} /);
  return end < 0 ? markdown.slice(start) : markdown.slice(start, start + heading.length + end);
}

export function table(markdown, heading) {
  const rows = section(markdown, heading).split("\n").filter((line) => line.trim().startsWith("|"));
  if (rows.length < 3) return [];
  const names = cells(rows[0]);
  return rows.slice(2).map((row) => Object.fromEntries(cells(row).map((cell, index) => [names[index], plain(cell)])));
}

export function bullets(markdown, heading) {
  return section(markdown, heading).split("\n").filter((line) => line.startsWith("- ")).map((line) => line.slice(2).trim());
}

export function released(changelog) {
  return /^## \[(\d+\.\d+\.\d+)\] - (\d{4}-\d{2}-\d{2})/m.exec(changelog)?.slice(1) ?? [];
}

export function unreleased(changelog) {
  const start = changelog.indexOf("## [Unreleased]");
  if (start < 0) return [];
  const rest = changelog.slice(start + 15);
  const end = rest.search(/\n## \[/);
  return rest.slice(0, end < 0 ? undefined : end).split("\n").filter((line) => line.startsWith("- ")).map((line) => line.slice(2));
}
