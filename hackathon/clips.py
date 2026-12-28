"""The nine clips: titles, points and when each point appears. Writes clips/clipN.json."""
import json, subprocess
CLIPS = [
 (1, "meet_gru", "Meet Gru", "Your study companion", [(1.5,"chart","Built for ages 12 to 18"),(4.5,"file","Learns from your material"),(8,"lock","AI that runs on the device")]),
 (2, "your_library", "Your library", "All your study material in one place", [(2,"file","PDF, Word, slides, scans"),(5,"folder","Folders, subjects and tags"),(9,"search","Search every file"),(16,"target","Jump to the right page")]),
 (3, "explain_anything", "Explain anything", "Answers from your own notes", [(2,"pen","Highlight and tap Explain"),(5,"target","Or Expand and Shorten"),(9.5,"file","Shows the line and page used"),(19,"check","Drops what your file can't back")]),
 (4, "hints_first", "Hints first", "Learn it, don't just copy it", [(1.5,"search","Ask a problem"),(8.5,"target","Hints, one step at a time"),(12.5,"file","Points you back to your notes"),(19,"check","Catches the wrong step")]),
 (5, "tests", "Tests and marking", "Practise from your own chapters", [(2,"file","Tests made from your files"),(7,"chart","Pick question kinds and levels"),(20,"check","Marked, with reasons"),(24.5,"target","Shows what you missed")]),
 (6, "diagrams", "Diagrams", "See how ideas connect", [(2,"chart","Mind maps and concept maps"),(7,"file","Built from your own file"),(13,"search","Tap a box to see its source")]),
 (7, "handwriting", "Handwriting", "Solve it the way you like", [(1,"pen","Write it by hand"),(10,"lock","Reads only when you ask"),(16,"check","You confirm what it read"),(27,"target","Marks the first wrong line")]),
 (8, "progress", "Progress and revision", "Remember it for the exam", [(2,"chart","Progress topic by topic"),(5.5,"target","Goals and exam dates"),(15,"file","Revision cards"),(20,"check","Rate how well you knew it")]),
 (9, "private_accessible", "Private and accessible", "Made for every learner", [(1.5,"lock","Offline, no account needed"),(4,"moon","Dark mode and high contrast"),(7.5,"pen","Dyslexia-friendly font"),(13,"folder","Files stay on your device")]),
]
SPEED = {7: 1.2}
for n, slug, title, subtitle, points in CLIPS:
    info = json.load(open(f"raw/clip{n}.json"))
    speed = SPEED.get(n, 1.0)
    cfg = {"recording": f"../raw/clip{n}.mp4", "out": f"clip{n}_{slug}.mp4", "number": n, "total": 9,
           "seconds": round(info["seconds"] / speed, 2), "cuts": info["cuts"], "speed": speed, "title": title, "subtitle": subtitle,
           "points": [{"at": a, "icon": i, "text": t} for a, i, t in points]}
    json.dump(cfg, open(f"clips/clip{n}.json", "w"), indent=1)
    print(n, cfg["seconds"])
print("total", round(sum(json.load(open(f"clips/clip{n}.json"))["seconds"] for n in range(1, 10)), 1))
