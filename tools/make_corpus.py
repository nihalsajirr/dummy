"""Writes assets/corpus.txt, our own small training text for the next-word network."""
import itertools
import pathlib
import random

kinds = {"mammal": ["dog", "cat", "cow", "whale", "bat"],
         "bird": ["sparrow", "parrot", "penguin", "crow", "eagle"],
         "fruit": ["mango", "banana", "apple", "orange"],
         "machine": ["robot", "phone", "computer"]}
ability = {"dog": "bark", "cat": "purr", "whale": "swim", "bat": "fly", "sparrow": "fly",
           "parrot": "talk", "penguin": "swim", "crow": "fly", "eagle": "fly", "robot": "work",
           "phone": "ring", "computer": "calculate"}
art = lambda w: ("an " if w[0] in "aeiou" else "a ") + w

lines = []
for kind, members in kinds.items():
    for m in members:
        lines.append(f"{art(m)} is {art(kind)}")
        if m in ability:
            lines.append(f"{art(m)} can {ability[m]}")
for kind in ["mammal", "bird"]:
    lines.append(f"{art(kind)} is an animal")
lines += ["an animal can breathe", "a fruit is a food", "a machine can work"]
for who, thing in itertools.product(["i", "they", "we"], ["mango", "music", "coding", "football", "tea"]):
    lines.append(f"{who} like {thing}")
for who, verb in itertools.product(["i", "we", "they"], ["learn java", "study python", "build a robot", "write code"]):
    lines.append(f"{who} {verb}")

random.Random(1).shuffle(lines)
out = pathlib.Path(__file__).resolve().parent.parent / "assets" / "corpus.txt"
out.write_text("\n".join(lines) + "\n")
print(len(lines), "sentences")
