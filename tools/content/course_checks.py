"""Looks for words that are taught twice, never practised, or used before they are taught.

It works on the finished content of all units in path order. It knows the regular forms of Spanish words. The
rest comes from lexicon.txt: irregular forms, names, and the grammar note from which a tense may be used.
"""

import re

WORD = re.compile(r"[a-záéíóúüñ]+")
QUOTED = re.compile(r"„([^”]*)”")
PLAIN = str.maketrans("áéíóú", "aeiou")
ACCENTED = str.maketrans("aeiou", "áéíóú")
PRONOUNS = ("me", "te", "se", "nos", "os", "lo", "la", "los", "las", "le", "les")

# Endings for -ar, -er, and -ir verbs, added to the stem.
TENSES = {
    "present": ("o as a amos áis an", "o es e emos éis en", "o es e imos ís en"),
    "gerund": ("ando", "iendo", "iendo"),
    "participle": ("ado", "ido", "ido"),
    "preterite": ("é aste ó amos asteis aron", "í iste ió imos isteis ieron", "í iste ió imos isteis ieron"),
    "imperfect": ("aba abas ábamos abais aban", "ía ías íamos íais ían", "ía ías íamos íais ían"),
    "future": ("aré arás ará aremos aréis arán", "eré erás erá eremos eréis erán", "iré irás irá iremos iréis irán"),
    "conditional": ("aría arías aríamos aríais arían", "ería erías eríamos eríais erían",
                    "iría irías iríamos iríais irían"),
    "imperative": ("a ad e en emos", "e ed a an amos", "e id a an amos"),
    "subjunctive": ("e es emos éis en", "a as amos áis an", "a as amos áis an"),
    "past-subjunctive": ("ara aras áramos arais aran ase ases ásemos aseis asen",
                         "iera ieras iéramos ierais ieran iese ieses iésemos ieseis iesen",
                         "iera ieras iéramos ierais ieran iese ieses iésemos ieseis iesen"),
}


class Lexicon:
    def __init__(self, text):
        self.names, self.forms, self.tenses, self.repeats, self.problems = set(), {}, {}, [], []
        for number, line in enumerate(text.splitlines(), start=1):
            line = line.split("#")[0].strip()
            if not line:
                continue
            key, colon, value = line.partition(":")
            key, value = key.strip(), value.strip()
            if not colon:
                self.problems.append(f"lexicon.txt, line {number}: expected \"key: words\"")
            elif key == "names":
                self.names |= set(words(value))
            elif key == "repeats":
                self.repeats.append(set(value.split()))
            elif key.startswith("tense "):
                tense = key.removeprefix("tense ")
                if tense not in TENSES:
                    self.problems.append(f"lexicon.txt, line {number}: unknown tense \"{tense}\"")
                self.tenses[tense] = value
            else:
                self.forms.setdefault(key, set()).update(words(value))


def words(text):
    return WORD.findall(text.lower())


def plurals(word):
    if word[-1] in "aeiouáéó":
        return {word, word + "s"}
    if word[-1] in "íú":
        # "menús", but also "esquíes" next to "esquís".
        return {word, word + "s", word + "es"}
    if word[-1] == "z":
        return {word, word[:-1] + "ces"}
    # "joven" gets an accent in "jóvenes". Words like "régimen", where the stress moves, belong in lexicon.txt.
    stressed = re.fullmatch("([a-zñü]*)([aeiou])([^aeiouáéíóúü]+[aeiou]n)", word)
    if stressed:
        return {word, stressed[1] + stressed[2].translate(ACCENTED) + stressed[3] + "es"}
    # "lunes" stays the same, but "mes" has only one syllable and becomes "meses".
    if word[-1] == "s" and word[-2] not in "áéíóú" and len(re.findall("[aeiouáéíóúü]+", word)) > 1:
        return {word}
    # "ratón" and "avión" lose their accent in "ratones" and "aviones", but "azúcar" and "país" keep it.
    loses_accent = word[-1] in "ns" and not re.search("[aeo][íú].$", word)
    short = word[:-2] + word[-2:].translate(PLAIN) if loses_accent else word
    return {word, short + "es"}


def verb_forms(infinitive, tense):
    base = infinitive.removesuffix("se")
    if base[-2:] not in ("ar", "er", "ir", "ír"):
        return set()
    index = ("ar", "er", "ir").index(base[-2:].replace("í", "i"))
    return {base[:-2] + ending for ending in TENSES[tense][index].split()}


def lexeme_forms(item):
    """What a learner can recognize after learning a word, without any further grammar."""
    main = words(item["es"])
    forms = set(main)
    kind = item.get("partOfSpeech")
    if kind == "noun":
        forms |= plurals(main[-1]) | {item["article"]}
    elif kind == "adjective":
        forms |= plurals(main[-1])
        if main[-1].endswith("o"):
            forms |= plurals(main[-1][:-1] + "a")
    elif kind == "verb":
        forms |= verb_forms(main[0], "present") | {main[0].removesuffix("se")}
    for feminine in words(item.get("feminineEs", "")):
        forms |= plurals(feminine)
    return forms


class Course:
    """The content files in path order, merged."""

    def __init__(self, files):
        self.items, self.lessons, self.clips = {}, [], []
        for content in files:
            for section, items in content.items():
                if section in ("vocabulary", "phrases", "sentences", "grammarNotes", "dialogues", "exercises", "lessons"):
                    self.items.update((item["id"], item) for item in items)
            self.lessons += content.get("lessons", [])
            self.clips += content.get("audioClips", [])

    def spanish_of_exercise(self, exercise):
        """What the learner reads, hears, or has to produce. Other accepted answers may use any words."""
        payload = exercise["payload"]
        kind = payload["type"]
        if kind == "translation":
            texts = [payload["prompt"]] if payload["direction"] == "es-to-pl" else payload["acceptedAnswers"][:1]
        elif kind == "cloze":
            texts = [payload["textEs"].replace("___", payload["acceptedAnswers"][0])]
        elif kind == "sentence-ordering":
            texts = [self.items[payload["sentenceId"]]["es"]]
        elif kind in ("multiple-choice", "listening"):
            texts = [payload.get("promptEs", "")]
            # Wrong forms are allowed as wrong answers, so only the right one has to be known.
            if payload["choicesLanguage"] == "es":
                texts.append(payload["choices"][payload["correctIndex"]])
            if kind == "listening":
                texts += self.spanish_of_item(payload["itemId"])
        else:
            texts = []
        return texts

    def spanish_of_item(self, item_id):
        item = self.items[item_id]
        if item_id.startswith("dialogue."):
            return [line["es"] for line in item["lines"]]
        if item_id.startswith("grammar."):
            return []
        return [item["es"]]


def explained_words(course, ids):
    """Spanish words quoted in the notes. Naming a word in an explanation is enough for using it once."""
    found = set()
    for item_id in ids:
        item = course.items[item_id]
        for field in ("notePl", "bodyPl", "titlePl", "explanationPl"):
            for quote in QUOTED.findall(item.get(field) or ""):
                found |= set(words(quote))
        for variant in item.get("regionalVariants", []):
            found |= set(words(variant["es"]))
    return found


def is_known(token, known, verbs):
    if token in known:
        return True
    # "levantarme", "decírselo", "siéntate"
    if verbs:
        rest = token
        for _ in range(2):
            pronoun = next((p for p in sorted(PRONOUNS, key=len, reverse=True) if rest.endswith(p)), None)
            if pronoun is None:
                return False
            rest = rest[:-len(pronoun)]
            if rest and (rest in verbs or rest.translate(PLAIN) in verbs):
                return True
    return False


def used_too_early(course, lexicon, skip=()):
    """One message for each lesson and word. The lessons in [skip] teach their words, but are not checked."""
    messages = []
    known = set(lexicon.names)
    verbs, tenses, introduced_verbs = set(), {"present"}, []
    for lesson in course.lessons:
        new = lesson["newItems"]
        for item_id in new:
            item = course.items[item_id]
            known |= lexicon.forms.get(item_id, set())
            if item_id.startswith("word."):
                known |= lexeme_forms(item)
                if item["partOfSpeech"] == "verb":
                    introduced_verbs.append(words(item["es"])[0])
            elif item_id.startswith("phrase."):
                known |= set(words(item["es"]))
            elif item_id.startswith("grammar."):
                for row in item.get("table", []):
                    known |= set(words(row["es"]))
        tenses |= {tense for tense, note in lexicon.tenses.items() if note in new}
        for verb in introduced_verbs:
            for tense in tenses:
                known |= verb_forms(verb, tense)
            verbs |= {verb.removesuffix("se")}
            verbs |= {form for t in tenses & {"gerund", "imperative"} for form in verb_forms(verb, t)}
        # Irregular imperatives such as "di" or "pon" also carry pronouns.
        verbs |= {form for i in new if i.startswith(("word.", "grammar.")) for form in lexicon.forms.get(i, set())}

        if lesson["id"] in skip:
            continue
        examples = [e for i in new for e in course.items[i].get("examples", [])]
        here = known | explained_words(course, new + examples + lesson["exercises"])
        texts = [(i, text) for i in new + examples for text in course.spanish_of_item(i)]
        texts += [(i, text) for i in lesson["exercises"] for text in course.spanish_of_exercise(course.items[i])]
        unknown = {}
        for where, text in texts:
            for token in words(text):
                if not is_known(token, here, verbs):
                    unknown.setdefault(token, where)
        messages += [f"{lesson['id']}: \"{token}\" in {where} is not taught or explained yet"
                     for token, where in unknown.items()]
    return messages


def taught_twice(course, lexicon):
    seen, messages = {}, []
    for lesson in course.lessons:
        for item_id in lesson["newItems"]:
            if not item_id.startswith(("word.", "phrase.")):
                continue
            key = " ".join(words(course.items[item_id]["es"]))
            first = seen.setdefault(key, item_id)
            if first != item_id and not any({first, item_id} <= group for group in lexicon.repeats):
                messages.append(f"{lesson['id']}: {item_id} repeats {first}, \"{course.items[item_id]['es']}\"")
    return messages


def not_practised(course):
    practised = {i for lesson in course.lessons for e in lesson["exercises"] for i in course.items[e]["practises"]}
    return [f"{lesson['id']}: no exercise practises {i}"
            for lesson in course.lessons for i in lesson["newItems"] if i not in practised]


def outside_lessons(course):
    """Items that no lesson, example, or exercise uses, so a learner never sees them."""
    used = {lesson["id"] for lesson in course.lessons}
    for lesson in course.lessons:
        used |= set(lesson["newItems"]) | set(lesson["exercises"])
    used |= {e for item in course.items.values() for e in item.get("examples", [])}
    return [f"{item_id} is not used anywhere" for item_id in course.items if item_id not in used]


def never_seen_again(course):
    """Words that no later lesson uses. Not a mistake, but recycling is how they are remembered."""
    texts = []
    for lesson in course.lessons:
        ids = lesson["newItems"] + [e for i in lesson["newItems"] for e in course.items[i].get("examples", [])]
        spoken = [t for i in ids for t in course.spanish_of_item(i)]
        spoken += [t for e in lesson["exercises"] for t in course.spanish_of_exercise(course.items[e])]
        texts.append({token for text in spoken for token in words(text)})
    later, result = set(), []
    for lesson, tokens in reversed(list(zip(course.lessons, texts))):
        result += [i for i in lesson["newItems"]
                   if i.startswith("word.") and not lexeme_forms(course.items[i]) - {course.items[i].get("article")} & later]
        later |= tokens
    return result[::-1]
