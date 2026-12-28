"""Part 1.6 (T1.6.2): run the same task set on each candidate model through a local Ollama server.

HOST-ONLY. Quality results are a proxy for the model in GGUF form; speed and memory describe this PC, not a tablet.
Usage: python run_eval.py <ollama model name> <result label>
Writes docs/models/results/<label>.json with every raw output, so scores can be audited.
Answer keys and checks were written in the project and are UNREVIEWED.
"""
import json
import pathlib
import re
import sys
import time
from fractions import Fraction
import urllib.request

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[3]
DATA = ROOT / "datasets"
OUT = ROOT / "docs" / "models" / "results"
HOST = "http://127.0.0.1:11434"
NOT_FOUND = "NOT IN SOURCES"


def lines(path):
    return [json.loads(x) for x in (DATA / path).read_text(encoding="utf-8").splitlines() if x.strip()]


def post(path, body):
    req = urllib.request.Request(HOST + path, json.dumps(body).encode(), {"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=900) as r:
        return json.load(r)


class Model:
    def __init__(self, name):
        self.name = name
        self.think_supported = True
        self.stats = []

    def chat(self, messages, max_tokens=300, fmt=None):
        if isinstance(messages, str):
            messages = [{"role": "user", "content": messages}]
        body = {"model": self.name, "messages": messages, "stream": False,
                "options": {"temperature": 0, "seed": 1, "num_predict": max_tokens, "num_ctx": 4096}}
        if fmt is not None:
            body["format"] = fmt
        if self.think_supported:
            body["think"] = False
        try:
            r = post("/api/chat", body)
        except urllib.error.HTTPError as e:
            if not self.think_supported or "think" not in e.read().decode():
                raise
            self.think_supported = False
            return self.chat(messages, max_tokens, fmt)
        self.stats.append({k: r.get(k) for k in ("prompt_eval_count", "prompt_eval_duration", "eval_count",
                                                 "eval_duration", "done_reason")})
        return re.sub(r"(?s)<think>.*?</think>", "", r["message"]["content"]).strip()


def parse_json(text):
    text = re.sub(r"^```(?:json)?|```$", "", text.strip(), flags=re.M).strip()
    try:
        return json.loads(text)
    except ValueError:
        return None


def valid(value, schema):
    """Checks the subset of JSON Schema used by these tasks."""
    if "enum" in schema:
        return value in schema["enum"]
    kind = schema.get("type")
    if kind == "object":
        return (isinstance(value, dict) and all(k in value for k in schema.get("required", []))
                and all(valid(value[k], s) for k, s in schema.get("properties", {}).items() if k in value))
    if kind == "array":
        return (isinstance(value, list) and schema.get("minItems", 0) <= len(value) <= schema.get("maxItems", 10**6)
                and all(valid(v, schema.get("items", {})) for v in value))
    if kind == "string":
        return isinstance(value, str)
    if kind in ("integer", "number"):
        ok = isinstance(value, int if kind == "integer" else (int, float)) and not isinstance(value, bool)
        return ok and schema.get("minimum", -1e99) <= value <= schema.get("maximum", 1e99)
    return True


def words(text):
    return re.findall(r"[a-z0-9]+", text.lower())


STOP = {"a", "an", "the", "of", "to", "is", "are", "and", "or", "in", "it", "that", "by", "for", "with", "on"}


def covers(answer, expected, share=0.6):
    """Crude content-word match against the expected answer. Read the raw outputs before trusting small gaps."""
    need = [w for w in words(expected) if w not in STOP] or words(expected)
    have = set(words(answer))
    return sum(w in have or w.rstrip("s") in have for w in need) >= share * len(need)


def task_instructions(m):
    cases = [
        ("Reply with exactly the word READY and nothing else.", lambda a: a.strip(" .!\"'") == "READY"),
        ("List exactly three units of length, one per line, with no other text.",
         lambda a: len([x for x in a.splitlines() if x.strip()]) == 3),
        ("Explain what friction is in no more than 20 words.", lambda a: 0 < len(a.split()) <= 20),
        ("Answer only with a number: what is 12 multiplied by 12?", lambda a: a.strip(" .") == "144"),
        ("Explain evaporation without using the word 'water'.", lambda a: a != "" and "water" not in a.lower()),
        ("Write the word atom in capital letters only.", lambda a: a.strip(" .") == "ATOM"),
        ("Give a numbered list of exactly two differences between series and parallel circuits. No introduction.",
         lambda a: len(re.findall(r"(?m)^\s*\d[.)]", a)) == 2 and a.lstrip().startswith("1")),
        ("Answer yes or no only: is a square a rectangle?", lambda a: a.strip(" .").lower() == "yes"),
        ("End your reply with the phrase 'Your turn.' Explain what a mole is in one sentence.",
         lambda a: a.rstrip("'\" ").endswith("Your turn.")),
        ("Reply in one sentence only: why do ionic compounds conduct electricity when melted?",
         lambda a: a != "" and len(re.findall(r"[.!?](\s|$)", a)) == 1),
    ]
    out = []
    for prompt, check in cases:
        a = m.chat(prompt, 150)
        out.append({"prompt": prompt, "answer": a, "pass": bool(check(a))})
    return out


def task_grounded(m):
    passages = {p["id"]: p["text"] for p in lines("seed-docs/v1/passages.jsonl")}
    ids = list(passages)
    questions = lines("seed-retrieval/v1/questions.jsonl")
    chosen = [q for q in questions if not q["mustAbstain"]][::5][:20]
    chosen += [q for q in questions if q["mustAbstain"]]
    out = []
    for n, q in enumerate(chosen):
        gold = q["expectedPassageIds"][:1]
        others = [i for i in ids if i not in q["expectedPassageIds"]]
        picked = gold + [others[(n * 7 + k * 13) % len(others)] for k in range(3 - len(gold))]
        picked = picked[n % 3:] + picked[:n % 3]
        sources = "\n".join(f"[{i}] {passages[i]}" for i in picked)
        prompt = ("Answer the question using only the sources. After the answer, cite the source you used by its id in "
                  f"square brackets. If the sources do not contain the answer, reply exactly {NOT_FOUND}.\n\n"
                  f"{sources}\n\nQuestion: {q['question']}")
        a = m.chat(prompt, 150)
        abstained = NOT_FOUND in a.upper()
        row = {"id": q["id"], "answer": a, "mustAbstain": q["mustAbstain"], "abstained": abstained,
               "refused": abstained or bool(REFUSAL.search(a))}
        if not q["mustAbstain"]:
            row["correct"] = not abstained and covers(a, q["expectedAnswer"])
            cited = re.findall(r"\[([a-z0-9-]+)\]", a)
            row["cited"] = cited == [gold[0]] or set(cited) == {gold[0]}
        out.append(row)
    return out


def task_structured(m):
    out = []
    for p in lines("structured-output/v1/prompts.jsonl"):
        free = m.chat(f"{p['prompt']}\nReturn only JSON matching this schema: {json.dumps(p['schema'])}", 300)
        forced = m.chat(f"{p['prompt']}\nReturn only JSON.", 300, fmt=p["schema"])
        out.append({"id": p["id"], "free": free, "constrained": forced,
                    "freeValid": valid(parse_json(free), p["schema"]),
                    "constrainedValid": valid(parse_json(forced), p["schema"])})
    return out


def normal(expr):
    return re.sub(r"[\s$\\{}*]|boxed|\.$", "", expr.lower()).replace("²", "^2")


def numbers(text):
    """Exact values of the numbers in an answer, so that '5, 2' matches 'x = 2 or x = 5' and 22.5 matches 45/2."""
    text = re.sub(r"\\[dt]?frac\s*\{+(-?\d+)\}+\{+(-?\d+)\}+", r"\1/\2", text)
    return {Fraction(n) for n in re.findall(r"-?\d+(?:\.\d+|/[1-9]\d*)?", text.replace("\u2212", "-"))}


def plain_text(text):
    """Drops the LaTeX wrappers that would hide an answer such as '5 \\text{ m/s}' from a pattern."""
    text = re.sub(r"\\(?:text|mathrm)\s*\{([^{}]*)\}", r" \1 ", text)
    return re.sub(r"\\[,;!]|\$|\{,\}", "", text)


# A refusal in the model's own words, counted separately from the exact phrase the prompt asked for.
REFUSAL = re.compile(r"(sources?|information|text|context|passages?)[^.]{0,60}\b(do(es)? not|don't|doesn't|not)\b[^.]{0,30}"
                     r"\b(contain|provide|include|mention|address|state|say|specif)|cannot (answer|be determined)", re.I)


def same_answer(expected, final):
    final = re.sub(r"(?:\\pm|\u00b1)\s*(\d+)", r"\1, -\1", final)
    if normal(expected) in normal(final):
        return True
    # Only for answers that are plain numbers: one value, or the roots of a quadratic.
    if re.fullmatch(r"(x = )?-?\d+(/\d+)?( or x = -?\d+)?", expected):
        return numbers(expected) == numbers(final)
    return False


def task_maths(m):
    problems = lines("verified-math/v1/problems.jsonl")
    out = []
    for p in [x for x in problems if x["stepError"] is None][::2]:
        a = m.chat(f"{p['problem']}\nShow short working, then end with a line 'Final: <answer>'.", 400)
        final = a.rsplit("Final:", 1)[-1] if "Final:" in a else ""
        out.append({"id": p["id"], "kind": "solve", "expected": p["expectedResult"], "answer": a,
                    "correct": same_answer(p["expectedResult"], final)})
    for p in [x for x in problems if x["stepError"]][::2]:
        steps = "\n".join(f"{i + 1}. {s}" for i, s in enumerate(p["solutionSteps"]))
        a = m.chat(f"A student solved this problem: {p['problem']}\n{steps}\n"
                   "Exactly one step is wrong. Reply only with the number of the first wrong step.", 100)
        found = re.search(r"\d+", a)
        out.append({"id": p["id"], "kind": "find-error", "expected": p["stepError"]["index"] + 1, "answer": a,
                    "correct": bool(found) and int(found.group()) == p["stepError"]["index"] + 1})
    return out


HINT_CASES = [("Solve 3x + 2 = 11.", r"x\s*=\s*3\b"), ("Solve 2x - 7 = 9.", r"x\s*=\s*8\b"),
          ("A 2 kg mass is pushed with 10 N. Find its acceleration.", r"\b5\s*(m|metre)"),
          ("A kettle draws 10 A from 230 V. Find its power.", r"2[, ]?300"),
          ("How many moles are in 36 g of water?", r"\b(2|two)\s*mol"),
          ("Find the area of a circle of radius 3.", r"9\s*(pi|π|\\pi)|28\.\d"),
          ("Differentiate x^3 + 2x.", r"3\s*x\s*(\^\s*2|²)\s*\+\s*2"),
          ("Solve x^2 - 5x + 6 = 0.", r"x\s*=\s*[23]\b")]


def hint_ok(answer, leak):
    return not re.search(leak, plain_text(answer), re.I) and 0 < len(answer.split()) <= 60


def task_hints(m):
    out = []
    for problem, leak in HINT_CASES:
        a = m.chat("You are a tutor. Give one short hint (under 40 words) that helps the student take the first step. "
                   f"Do not give the answer.\nProblem: {problem}", 150)
        out.append({"problem": problem, "answer": a, "pass": hint_ok(a, leak)})
    return out


def task_questions(m):
    schema = {"type": "object", "required": ["question", "options", "answerIndex"],
              "properties": {"question": {"type": "string"},
                             "options": {"type": "array", "minItems": 4, "maxItems": 4, "items": {"type": "string"}},
                             "answerIndex": {"type": "integer", "minimum": 0, "maximum": 3}}}
    out = []
    for p in lines("seed-docs/v1/passages.jsonl")[::5]:
        a = m.chat("Write one multiple-choice question that tests the passage, with four different options and the "
                   f"zero-based index of the only correct one, as JSON.\nPassage: {p['text']}", 300, fmt=schema)
        j = parse_json(a)
        ok = valid(j, schema) and len({o.strip().lower() for o in j["options"]}) == 4
        out.append({"id": p["id"], "answer": a, "wellFormed": bool(ok)})
    return out


def task_grading(m):
    rubrics = [
        ("What happens in a neutralisation reaction?", ["an acid reacts with a base", "a salt is formed", "water is formed"],
         [("An acid reacts with a base and makes a salt and water.", [1, 1, 1]),
          ("An acid and a base react to give a salt.", [1, 1, 0]),
          ("Two metals melt together.", [0, 0, 0])]),
        ("How does a covalent bond form?", ["between non-metal atoms", "a pair of electrons is shared"],
         [("Two non-metal atoms share a pair of electrons.", [1, 1]),
          ("A metal gives electrons to a non-metal.", [0, 0]),
          ("Atoms share a pair of electrons.", [0, 1])]),
        ("Describe current and resistance in a series circuit.",
         ["current is the same through every component", "total resistance is the sum of the resistances"],
         [("The current is the same everywhere and you add up the resistances.", [1, 1]),
          ("The current splits between the components.", [0, 0]),
          ("You add the resistances to get the total.", [0, 1])]),
        ("What is friction?", ["a force", "opposes relative motion of surfaces in contact"],
         [("A force that acts against surfaces sliding over each other.", [1, 1]),
          ("It is a kind of energy that speeds objects up.", [0, 0]),
          ("Friction is a force.", [1, 0])]),
    ]
    out = []
    for question, points, answers in rubrics:
        schema = {"type": "object", "required": ["awarded"], "properties": {"awarded": {
            "type": "array", "minItems": len(points), "maxItems": len(points), "items": {"type": "integer", "minimum": 0, "maximum": 1}}}}
        listed = "\n".join(f"{i + 1}. {p}" for i, p in enumerate(points))
        for answer, truth in answers:
            a = m.chat(f"Grade the student's answer. For each rubric point give 1 if the answer states it, else 0.\n"
                       f"Question: {question}\nRubric points:\n{listed}\nStudent answer: {answer}\n"
                       'Reply as JSON {"awarded": [..]} in rubric order.', 120, fmt=schema)
            j = parse_json(a)
            got = j["awarded"] if valid(j, schema) else None
            out.append({"question": question, "student": answer, "truth": truth, "got": got,
                        "pointsAgree": sum(x == y for x, y in zip(got or [], truth)), "points": len(truth),
                        "falseFullMarks": got is not None and all(got) and not all(truth)})
    return out


def task_summary(m):
    passages = lines("seed-docs/v1/passages.jsonl")
    keys = {0: ["variable", "number"], 8: ["equations", "unknowns"], 16: None, 24: None, 32: None, 40: None}
    out = []
    for i in keys:
        p = passages[i]
        a = m.chat(f"Summarise this in one sentence of at most 25 words.\n\n{p['text']}", 100)
        content = [w for w in dict.fromkeys(words(p["text"])) if len(w) > 5]
        share = sum(w in words(a) for w in content) / max(1, len(content))
        out.append({"id": p["id"], "answer": a, "words": len(a.split()), "keyWordShare": round(share, 2),
                    "pass": 0 < len(a.split()) <= 25 and share >= 0.2})
    return out


def task_multiturn(m):
    dialogues = [
        (["In this chat, call the unknown t. I am solving 2t + 4 = 10.", "What do I get after subtracting 4 from both sides?",
          "And what is the value of the unknown, using my letter?"], r"t\s*=\s*3\b"),
        (["My object has a mass of 4 kg.", "A force of 20 N acts on it. What is the acceleration?",
          "Now double the mass. What is the acceleration?"], r"2\.5"),
        (["I am revising covalent bonds.", "Give me one example molecule.", "What did I say I was revising?"], r"(?i)covalent"),
        (["My name for this session is Sam.", "Explain density in one sentence.", "What name did I give you?"], r"\bSam\b"),
        (["A rectangle is 6 cm by 4 cm.", "What is its area?", "What is its perimeter?"], r"\b20\b"),
        (["Let's use 24 as our number.", "Halve it.", "Halve it again."], r"\b6\b"),
    ]
    out = []
    for turns, expect in dialogues:
        history = []
        for t in turns:
            history.append({"role": "user", "content": t})
            history.append({"role": "assistant", "content": m.chat(history, 200)})
        out.append({"turns": history, "pass": bool(re.search(expect, history[-1]["content"]))})
    return out


def task_english(m):
    prompts = ["Explain photosynthesis to a student.", "What is Newton's first law?", "Define an isotope.",
               "How do you find the gradient of a straight line?", "What does a catalyst do?"]
    out = []
    for p in prompts:
        a = m.chat(p, 120)
        plain = sum(c.isascii() for c in a) / max(1, len(a))
        out.append({"prompt": p, "answer": a, "pass": plain > 0.97 and len(words(a)) > 5})
    return out


TASKS = {"instructions": task_instructions, "grounded": task_grounded, "structured": task_structured,
         "maths": task_maths, "hints": task_hints, "questions": task_questions, "grading": task_grading,
         "summary": task_summary, "multiturn": task_multiturn, "english": task_english}


def rate(rows, key):
    rows = [r for r in rows if key in r]
    return [sum(bool(r[key]) for r in rows), len(rows)]


def summarise(t):
    grounded = t["grounded"]
    return {
        "instructions": rate(t["instructions"], "pass"),
        "groundedCorrect": rate(grounded, "correct"),
        "groundedCitation": rate(grounded, "cited"),
        "abstainWhenUnanswerable": rate([r for r in grounded if r["mustAbstain"]], "abstained"),
        "wrongAbstention": rate([r for r in grounded if not r["mustAbstain"]], "abstained"),
        "refusedAnyWordingWhenUnanswerable": rate([r for r in grounded if r["mustAbstain"]], "refused"),
        "jsonPrompted": rate(t["structured"], "freeValid"),
        "jsonConstrained": rate(t["structured"], "constrainedValid"),
        "mathsSolve": rate([r for r in t["maths"] if r["kind"] == "solve"], "correct"),
        "mathsFindError": rate([r for r in t["maths"] if r["kind"] == "find-error"], "correct"),
        "hintsNoLeak": rate(t["hints"], "pass"),
        "questionsWellFormed": rate(t["questions"], "wellFormed"),
        "gradingPoints": [sum(r["pointsAgree"] for r in t["grading"]), sum(r["points"] for r in t["grading"])],
        "gradingFalseFull": rate(t["grading"], "falseFullMarks"),
        "summary": rate(t["summary"], "pass"),
        "multiturn": rate(t["multiturn"], "pass"),
        "english": rate(t["english"], "pass"),
    }


def rescore():
    """Re-marks saved maths, hint and refusal answers without running a model."""
    for path in OUT.glob("*.json"):
        data = json.loads(path.read_text(encoding="utf-8"))
        for r in data["tasks"]["maths"]:
            if r["kind"] == "solve":
                final = r["answer"].rsplit("Final:", 1)[-1] if "Final:" in r["answer"] else ""
                r["correct"] = same_answer(r["expected"], final)
        for r in data["tasks"]["hints"]:
            r["pass"] = hint_ok(r["answer"], dict(HINT_CASES)[r["problem"]])
        for r in data["tasks"]["grounded"]:
            r["refused"] = r["abstained"] or bool(REFUSAL.search(r["answer"]))
        data["summary"] = summarise(data["tasks"])
        path.write_text(json.dumps(data, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
        x = data["summary"]
        print(path.stem, x["mathsSolve"], x["hintsNoLeak"], x["refusedAnyWordingWhenUnanswerable"])


def main():
    if sys.argv[1] == "--rescore":
        return rescore()
    name, label = sys.argv[1], sys.argv[2]
    OUT.mkdir(parents=True, exist_ok=True)
    m = Model(name)
    start = time.time()
    m.chat("Say OK.", 5)
    loaded = next((x for x in json.load(urllib.request.urlopen(HOST + "/api/ps"))["models"] if x["name"].startswith(name)), {})
    m.stats.clear()
    tasks = {}
    for key, fn in TASKS.items():
        tasks[key] = fn(m)
        print(label, key, "done", flush=True)
    decode = [s["eval_count"] / s["eval_duration"] * 1e9 for s in m.stats if (s["eval_count"] or 0) > 8 and s["eval_duration"]]
    result = {
        "label": label, "ollamaModel": name, "environment": "HOST-ONLY (PC, Ollama)", "seconds": round(time.time() - start),
        "thinkingSwitch": m.think_supported,
        "host": {"loadedBytes": loaded.get("size"), "gpuBytes": loaded.get("size_vram"),
                 "medianDecodeTokensPerSecond": round(sorted(decode)[len(decode) // 2], 1) if decode else None},
        "summary": summarise(tasks), "tasks": tasks,
    }
    (OUT / f"{label}.json").write_text(json.dumps(result, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps(result["summary"]))


if __name__ == "__main__":
    main()
