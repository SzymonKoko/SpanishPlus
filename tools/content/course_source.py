"""Reads the compact lesson source of one unit and turns it into the content format of the app.

The format is described in docs/AUTHORING.md. Nothing here knows Spanish; course_checks.py does.
"""

import re
import unicodedata
from contextlib import contextmanager

LISTS = ("vocabulary", "phrases", "sentences", "grammarNotes", "dialogues", "exercises", "lessons")
PARTS_OF_SPEECH = {
    "v": "verb", "adj": "adjective", "adv": "adverb", "pron": "pronoun", "prep": "preposition",
    "conj": "conjunction", "num": "numeral", "ask": "interrogative",
}
SKILLS = {
    "match": "vocabulary", "recall": "vocabulary", "cloze": "grammar", "translate": "grammar",
    "understand": "reading", "order": "grammar", "choice": "vocabulary", "listen": "listening",
}


class SourceError(Exception):
    pass


@contextmanager
def naming_line(number, header):
    """Every mistake in a block names its line, also one that Python notices first, such as a missing part."""
    try:
        yield
    except SourceError as error:
        raise error if str(error).startswith("line") else SourceError(f"line {number}: {error}")
    except (ValueError, KeyError) as error:
        raise SourceError(f"line {number}: \"{header}\" has a missing, extra, or unknown part") from error


def slug(text):
    """"¿Cómo estás?" becomes "como-estas"."""
    plain = unicodedata.normalize("NFD", text.lower())
    plain = "".join(c for c in plain if not unicodedata.combining(c))
    return "-".join(re.findall(r"[a-z0-9]+", plain))


def read_blocks(text):
    """(line number, header, [(line number, key, value)]) for each unindented line with its indented lines."""
    blocks = []
    for number, line in enumerate(text.splitlines(), start=1):
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        if not line[0].isspace():
            blocks.append((number, line.strip(), []))
            continue
        if not blocks:
            raise SourceError(f"line {number}: an indented line needs a header above it")
        line = line.strip()
        if line.startswith("- "):
            blocks[-1][2].append((number, "-", line[2:].strip()))
        else:
            key, colon, value = line.partition(":")
            if not colon or not value.strip():
                raise SourceError(f"line {number}: expected \"key: value\"")
            blocks[-1][2].append((number, key.strip(), value.strip()))
    return blocks


def pair(number, text):
    left, equals, right = text.partition(" = ")
    if not equals:
        raise SourceError(f"line {number}: expected \"Spanish = Polish\"")
    return left.strip(), right.strip()


def parts(text):
    return [part.strip() for part in text.split("|")]


class UnitCompiler:
    """[others] holds the items of all other units by ID, so that a unit can refer to them."""

    def __init__(self, text, others):
        self.blocks = read_blocks(text)
        self.others = others
        self.items = {}
        self.content = {name: [] for name in LISTS}
        self.units, self.placement = [], []
        self.lesson = None
        self.common = None

    def compile(self):
        # Exercises may refer to anything in the unit, so they are read last.
        exercises = []
        for number, header, fields in self.blocks:
            kind, _, rest = header.partition(" ")
            if kind.rstrip("!") in SKILLS:
                if self.lesson is None:
                    raise SourceError(f"line {number}: an exercise needs a lesson above it")
                exercises.append((self.lesson, number, kind, rest.strip(), fields))
                continue
            with naming_line(number, header):
                self.add(number, kind, rest.strip(), fields)
        for lesson, number, kind, rest, fields in exercises:
            with naming_line(number, f"{kind} {rest}"):
                self.add_exercise(lesson, kind, rest, fields)
        return {"schemaVersion": 1, "units": self.units, "placement": self.placement, **self.content}

    # Items

    def add(self, number, kind, rest, fields):
        if kind == "unit":
            name, level, topic, title = parts(rest)
            self.common = {"cefr": level, "topics": [topic]}
            self.units.append({"id": f"unit.{name}", "titlePl": title, "cefr": level, "lessons": []})
        elif self.common is None:
            raise SourceError("the file must start with a unit")
        elif kind == "lesson":
            name, title = parts(rest)
            self.lesson = {"id": f"lesson.{name}", "titlePl": title, **self.common, "newItems": [], "exercises": []}
            self.put("lessons", self.lesson)
            self.units[-1]["lessons"].append(self.lesson["id"])
        elif self.lesson is None:
            raise SourceError(f"\"{kind}\" needs a lesson above it")
        elif kind.split(".")[0] == "n" or kind in PARTS_OF_SPEECH:
            self.add_word(kind, *pair(number, rest), fields)
        elif kind == "phrase":
            self.add_phrase(*pair(number, rest), fields)
        elif kind == "grammar":
            self.add_grammar(*pair(number, rest), fields)
        elif kind == "dialogue":
            self.add_dialogue(*pair(number, rest), fields)
        else:
            raise SourceError(f"unknown kind \"{kind}\"")

    def put(self, section, item):
        if item["id"] in self.items or item["id"] in self.others:
            raise SourceError(f"{item['id']} exists already. Give the new item its own \"id:\"")
        self.items[item["id"]] = item
        self.content[section].append(item)

    def introduce(self, section, item):
        self.put(section, item)
        self.lesson["newItems"].append(item["id"])

    def add_word(self, kind, es, pl, fields):
        fields = Fields(fields)
        es, _, feminine = (part.strip() for part in es.partition(" / "))
        item = {"id": f"word.{fields.one('id') or slug(es)}", "es": es, "pl": pl}
        if kind.split(".")[0] == "n":
            _, gender, *article = kind.split(".")
            item["partOfSpeech"] = "noun"
            item["gender"] = {"m": "masculine", "f": "feminine"}[gender]
            item["article"] = article[0] if article else {"m": "el", "f": "la"}[gender]
        else:
            item["partOfSpeech"] = PARTS_OF_SPEECH[kind]
        if feminine:
            item["feminineEs"] = feminine
        item.update(self.common)
        item["examples"] = self.examples(fields)
        self.finish(item, fields)
        self.introduce("vocabulary", item)

    def add_phrase(self, es, pl, fields):
        fields = Fields(fields)
        item = {"id": f"phrase.{fields.one('id') or slug(es)}", "es": es, "pl": pl}
        register = fields.one("register")
        if register:
            item["register"] = register
        item.update(self.common)
        self.finish(item, fields)
        self.introduce("phrases", item)

    def finish(self, item, fields):
        note = fields.one("note")
        if note:
            item["notePl"] = note
        variants = []
        for key, region in (("latam", "latin-america"), ("spain", "spain")):
            for value in fields.all(key):
                es, *about = parts(value)
                variants.append({"es": es, "region": region, **({"notePl": about[0]} if about else {})})
        if variants:
            item["regionalVariants"] = variants
        item["audio"] = {"type": "unavailable"}
        fields.check_all_used()

    def examples(self, fields):
        ids = []
        for number, value in fields.numbered("e"):
            if value.startswith("@"):
                ids.append(self.find(value[1:], ("sentence", "phrase"))["id"])
                continue
            text, _, note = value.partition(" // ")
            es, pl = pair(number, text)
            same = next((item for item in self.all_items()
                         if item["id"].startswith("sentence.") and item["es"] == es), None)
            if same:
                if same["pl"] != pl:
                    raise SourceError(f"line {number}: {same['id']} has another translation: \"{same['pl']}\"")
                ids.append(same["id"])
                continue
            item = {"id": f"sentence.{slug(es)}", "es": es, "pl": pl, **self.common}
            if note:
                item["notePl"] = note.strip()
            item["audio"] = {"type": "unavailable"}
            self.put("sentences", item)
            ids.append(item["id"])
        return ids

    def add_grammar(self, name, title, fields):
        fields = Fields(fields)
        item = {"id": f"grammar.{name}", "titlePl": title, "bodyPl": fields.needed("body")}
        rows = [dict(zip(("label", "es", "pl"), parts(row), strict=True)) for row in fields.all("row")]
        if rows:
            item["table"] = rows
        item.update(self.common)
        item["examples"] = self.examples(fields)
        fields.check_all_used()
        self.introduce("grammarNotes", item)

    def add_dialogue(self, name, title, fields):
        fields = Fields(fields)
        lines = []
        for number, line in fields.numbered("-"):
            speaker, _, text = line.partition(": ")
            es, pl = pair(number, text)
            lines.append({"speaker": speaker, "es": es, "pl": pl, "audio": {"type": "unavailable"}})
        item = {"id": f"dialogue.{name}", "titlePl": title, "situationPl": fields.needed("situation"),
                **self.common, "lines": lines}
        fields.check_all_used()
        self.introduce("dialogues", item)

    # Exercises

    def add_exercise(self, lesson, kind, rest, fields):
        fields = Fields(fields)
        head, _, targets = rest.partition("<-")
        name, *skill = head.split()
        placement = kind.endswith("!")
        kind = kind.rstrip("!")
        practises = [self.find(target)["id"] for target in targets.split(",") if target.strip()]
        payload = getattr(self, f"payload_{kind}")(fields, practises)
        item = {"id": f"exercise.{name}", **self.common, "skill": skill[0] if skill else SKILLS[kind],
                "practises": list(dict.fromkeys(practises))}
        why = fields.one("why")
        if why:
            item["explanationPl"] = why
        item["payload"] = payload
        fields.check_all_used()
        self.put("exercises", item)
        lesson["exercises"].append(item["id"])
        if placement:
            self.placement.append(item["id"])

    def payload_match(self, fields, practises):
        ids = [self.find(name, ("word", "phrase"))["id"] for name in fields.needed("items").split(",")]
        practises += ids
        return {"type": "matching", "itemIds": ids}

    def payload_recall(self, fields, practises):
        item = self.find(fields.needed("item"), ("word", "phrase"))["id"]
        practises.append(item)
        return {"type": "recall-card", "itemId": item, "direction": fields.one("direction") or "pl-to-es"}

    def payload_cloze(self, fields, practises):
        payload = {"type": "cloze", "textEs": fields.needed("es"), "pl": fields.needed("pl"),
                   "acceptedAnswers": parts(fields.needed("answers"))}
        base = fields.one("base")
        return {**payload, "baseFormEs": base} if base else payload

    def payload_translate(self, fields, practises):
        return {"type": "translation", "direction": "pl-to-es", "prompt": fields.needed("pl"),
                "acceptedAnswers": parts(fields.needed("answers"))}

    def payload_understand(self, fields, practises):
        return {"type": "translation", "direction": "es-to-pl", "prompt": fields.needed("es"),
                "acceptedAnswers": parts(fields.needed("answers"))}

    def payload_order(self, fields, practises):
        tokens = [token.strip() for token in fields.needed("tokens").split("/")]
        payload = {"type": "sentence-ordering", "sentenceId": self.find_text(" ".join(tokens))["id"], "tokens": tokens}
        orders = [[token.strip() for token in order.split("/")] for order in fields.all("also")]
        return {**payload, "alternativeOrders": orders} if orders else payload

    def payload_choice(self, fields, practises):
        payload = {"type": "multiple-choice", "promptPl": fields.needed("ask")}
        es, dialogue = fields.one("es"), fields.one("dialogue")
        if es:
            payload["promptEs"] = es
        if dialogue:
            payload["dialogueId"] = self.find(dialogue, ("dialogue",))["id"]
        return {**payload, **self.options(fields)}

    def payload_listen(self, fields, practises):
        heard = fields.needed("hear")
        item = self.find_text(heard, required=False) or self.find(heard)
        if not item["id"].startswith("sentence."):
            practises.append(item["id"])
        return {"type": "listening", "itemId": item["id"], "promptPl": fields.needed("ask"), **self.options(fields)}

    def options(self, fields):
        polish, spanish = fields.one("options"), fields.one("options-es")
        if (polish is None) == (spanish is None):
            raise SourceError("give either \"options\" in Polish or \"options-es\"")
        choices = parts(polish or spanish)
        correct = [index for index, choice in enumerate(choices) if choice.startswith("*")]
        if len(correct) != 1:
            raise SourceError("mark exactly one option as right with *")
        return {"choicesLanguage": "pl" if polish else "es", "choices": [c.lstrip("*").strip() for c in choices],
                "correctIndex": correct[0]}

    # References

    def all_items(self):
        yield from self.items.values()
        yield from self.others.values()

    def find(self, name, kinds=("word", "phrase", "grammar", "dialogue")):
        name = name.strip()
        candidates = [name] if name.split(".")[0] in kinds and "." in name else [f"{k}.{slug(name)}" for k in kinds]
        for source in (self.items, self.others):
            found = [source[i] for i in candidates if i in source]
            if len(found) > 1:
                raise SourceError(f"\"{name}\" can be {' or '.join(i['id'] for i in found)}. Write the whole ID")
            if found:
                return found[0]
        raise SourceError(f"\"{name}\" is not a known {' or '.join(kinds)}")

    def find_text(self, text, required=True):
        """The sentence with this text. Case, spaces, and punctuation do not matter."""
        for item in self.all_items():
            if item["id"].startswith("sentence.") and slug(item["es"]) == slug(text):
                return item
        if required:
            raise SourceError(f"no example sentence says \"{text}\"")
        return None


class Fields:
    """The indented lines of one block. Reports what nobody asked for, so a typo in a key is not ignored."""

    def __init__(self, fields):
        self.fields = fields
        self.used = set()

    def numbered(self, key):
        self.used.add(key)
        return [(number, value) for number, name, value in self.fields if name == key]

    def all(self, key):
        return [value for _, value in self.numbered(key)]

    def one(self, key):
        values = self.all(key)
        if len(values) > 1:
            raise SourceError(f"\"{key}\" is given more than once")
        return values[0] if values else None

    def needed(self, key):
        value = self.one(key)
        if value is None:
            raise SourceError(f"\"{key}\" is missing")
        return value

    def check_all_used(self):
        for number, name, _ in self.fields:
            if name not in self.used:
                raise SourceError(f"line {number}: \"{name}\" is not known here")
