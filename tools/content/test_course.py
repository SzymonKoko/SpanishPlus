"""Tests of the authoring tools. Run from the repository root: python tools/content/test_course.py"""

import sys
import unittest
from pathlib import Path

import course
import course_checks as checks
from course_source import SourceError, UnitCompiler, slug

SAMPLE = Path("app/src/test/resources/authoring/sample.txt")
BUILT = SAMPLE.with_suffix(".json")


def compile_text(text, others=None):
    return UnitCompiler(text, others or {}).compile()


def lesson(name, body):
    return f"unit {name} | A1 | food | Dział\nlesson {name} | Lekcja\n{body}\n"


def messages(check, *sources, lexicon="names: Ana Madrid"):
    files = [compile_text(source) for source in sources]
    return check(checks.Course(files), checks.Lexicon(lexicon))


class SourceTest(unittest.TestCase):
    maxDiff = None

    def test_the_sample_gives_the_stored_result(self):
        """ContentLoaderTest validates the stored result with the rules of the app."""
        self.assertEqual(BUILT.read_text(encoding="utf-8"), course.dump(compile_text(SAMPLE.read_text(encoding="utf-8"))))

    def test_slugs(self):
        self.assertEqual("como-estas", slug("¿Cómo estás?"))
        self.assertEqual("ano", slug("año"))

    def test_mistakes_name_the_line(self):
        for body, expected in {
            "n.m pan = chleb\n  exmaple: Hay pan.": "line 4: \"exmaple\" is not known here",
            "n.m pan chleb": "line 3: expected",
            "n.m pan = chleb\nn.m pan = chleb": "line 4: word.pan exists already",
            "cloze a <- pan\n  es: ___\n  pl: a\n  answers: b": "line 3: \"pan\" is not a known",
            "choice a\n  ask: Co?\n  options: a | b | c": "line 3: mark exactly one",
            "order a\n  tokens: Hay / pan": "line 3: no example sentence says",
            "verb pan = chleb": "line 3: unknown kind",
            "n.x pan = chleb": "line 3: \"n.x pan = chleb\" has a missing, extra, or unknown part",
            "grammar a = Tytuł\n  body: Opis.\n  row: yo | soy": "line 3: \"grammar a = Tytuł\" has a missing",
            "n.m año = rok\nn.m ano = odbyt": "line 4: word.ano exists already. Give the new item its own \"id:\"",
        }.items():
            with self.subTest(body), self.assertRaises(SourceError) as error:
                compile_text(lesson("a", body))
            self.assertIn(expected, str(error.exception))

    def test_a_unit_and_a_lesson_need_all_their_parts(self):
        for text, line in {"unit a | A1 | Dział": 1, "unit a | A1 | food | Dział | b": 1,
                           "unit a | A1 | food | Dział\nlesson a": 2}.items():
            with self.subTest(text), self.assertRaises(SourceError) as error:
                compile_text(text)
            self.assertIn(f"line {line}: ", str(error.exception))

    def test_a_sentence_is_written_once_and_keeps_its_translation(self):
        same = "n.m pan = chleb\n  e: Hay pan. = Jest chleb.\nadv hay = jest\n  e: Hay pan. = "
        self.assertEqual(1, len(compile_text(lesson("a", same + "Jest chleb."))["sentences"]))
        with self.assertRaises(SourceError):
            compile_text(lesson("a", same + "Mamy chleb."))


class ChecksTest(unittest.TestCase):
    def test_a_word_used_before_it_is_taught(self):
        first = lesson("a", "n.m pan = chleb\n  e: Pan con queso. = Chleb z serem.")
        second = lesson("b", "prep con = z\n  e: @sentence.pan-con-queso")
        items = {item["id"]: item for item in compile_text(first)["sentences"]}
        files = [compile_text(first), compile_text(second, items)]
        found = checks.used_too_early(checks.Course(files), checks.Lexicon(""))
        self.assertEqual(['lesson.a: "con"', 'lesson.a: "queso"', 'lesson.b: "queso"'],
                         [message.split(" in ")[0] for message in found])

    def test_explained_words_names_and_regular_forms_are_known(self):
        text = lesson("a", "n.f luz = światło\n  note: „Hay” znaczy „jest”.\n  e: Hay luces. = Są światła.\n"
                           "v hablar = mówić\n  e: Ana habla. = Ana mówi.")
        self.assertEqual([], messages(checks.used_too_early, text))

    def test_a_tense_is_known_from_its_grammar_note(self):
        verb = "v hablar = mówić\n  e: Hablé. = Mówiłem."
        note = "grammar past = Czas przeszły\n  body: Opis.\n  e: @sentence.hable\n"
        lexicon = "tense preterite: grammar.past"
        self.assertEqual(1, len(messages(checks.used_too_early, lesson("a", verb), lexicon=lexicon)))
        self.assertEqual([], messages(checks.used_too_early, lesson("a", verb + "\n" + note), lexicon=lexicon))

    def test_pronouns_attached_to_a_verb(self):
        for token in ("levantarme", "comprarlo", "comprármelo", "cómpralo"):
            self.assertTrue(checks.is_known(token, set(), {"levantar", "comprar", "compra"}), token)
        self.assertFalse(checks.is_known("mesa", set(), {"comprar"}))

    def test_plurals(self):
        for group in (
            "casa casas, noche noches, café cafés, sofá sofás, bebé bebés, pie pies, taxi taxis",
            "luz luces, pez peces, lápiz lápices, raíz raíces, actriz actrices",
            "hotel hoteles, árbol árboles, fácil fáciles, azúcar azúcares, baúl baúles, ciudad ciudades, rey reyes",
            "ratón ratones, avión aviones, león leones, estación estaciones, jardín jardines, alemán alemanes",
            "pan panes, tren trenes, joven jóvenes, examen exámenes, imagen imágenes, orden órdenes, origen orígenes",
            "inglés ingleses, portugués portugueses, autobús autobuses, interés intereses, país países, mes meses",
            "lunes lunes, crisis crisis, paraguas paraguas, cumpleaños cumpleaños",
        ):
            for word, plural in (pair.split() for pair in group.split(", ")):
                with self.subTest(word):
                    self.assertEqual({word, plural}, checks.plurals(word))
        self.assertEqual({"esquí", "esquís", "esquíes"}, checks.plurals("esquí"))

    def test_a_repeated_word_needs_a_reason(self):
        twice = lesson("a", "n.m pan = chleb\n  e: Pan. = Chleb.\nn.m pan = bułka\n  id: pan-2\n  e: @sentence.pan")
        self.assertEqual(1, len(messages(checks.taught_twice, twice)))
        self.assertEqual([], messages(checks.taught_twice, twice, lexicon="repeats: word.pan word.pan-2"))

    def test_unused_words(self):
        built = checks.Course([compile_text(lesson("a", "n.m pan = chleb\n  e: Pan. = Chleb."))])
        self.assertEqual(["lesson.a: no exercise practises word.pan"], checks.not_practised(built))
        self.assertEqual([], checks.outside_lessons(built))
        self.assertEqual(["word.pan"], checks.never_seen_again(built))


class CourseTest(unittest.TestCase):
    def test_the_course_in_the_app_has_no_problems(self):
        self.assertEqual([], course.check()[0])


if __name__ == "__main__":
    if "--update-sample" in sys.argv:
        BUILT.write_text(course.dump(compile_text(SAMPLE.read_text(encoding="utf-8"))), encoding="utf-8", newline="\n")
        sys.exit()
    unittest.main()
