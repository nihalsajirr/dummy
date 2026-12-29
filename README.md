# Dummy

**Current version: 0.3** (early prototype)

A small experimental AI written from scratch. No external APIs, no pretrained models, no internet permission.

## Modules (src/com/dummy/assistant)
- language: tokenizer, grammar word lists, parser (sentence to subject / relation / object)
- knowledge: fact store; taught facts override built-in ones
- memory: facts and history in app-private files
- cognition: inheritance, exceptions, comparison chains, arithmetic, dialogue context
- response: builds sentences from facts
- neural: next-word network (embeddings, tanh layer, softmax, backpropagation, Adam)

## What is hand-written rather than learned
The grammar rules, word lists (verbs, comparatives, greetings), reply sentence frames,
commands and built-in facts (assets/knowledge.txt). The neural network is separate and
is never used to answer questions.

## Build and test

`build.sh` needs a Linux environment with a JDK and the Android build tools listed at the top of the script. The signing key is not included; the script creates a new one if it is missing. An APK signed with a new key cannot update an installed copy signed with a different key.

    ./build.sh
    python3 tools/make_corpus.py
    javac -d build/host $(find src/com/dummy/assistant -mindepth 2 -name '*.java') tools/Train.java test/Chat.java test/com/dummy/assistant/neural/GradientCheck.java
    java -cp build/host com.dummy.assistant.neural.GradientCheck
    java -cp build/host Train
    java -cp build/host Chat /tmp/memory

## Download

[Dummy 0.3 APK](releases/Dummy_0_3.apk), for Android 6.0 or later.

## License

Copyright (c) 2026 Nihal Sajirr. All Rights Reserved. See [LICENSE](LICENSE).
