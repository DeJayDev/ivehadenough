# ivehadenough

A Paper 26.4.1 plugin that lets players with [JEI](https://github.com/mezz/JustEnoughItems) (the Just Enough Items recipe viewer mod) use the features that need JEI on the server: moving a recipe's ingredients into the crafting grid, and cheat mode for giving, deleting and setting hotbar items.

Cheat mode is available to players in creative mode, or with the `minecraft.command.give` permission.

The plugin doesn't send the server's recipes to clients (Fabric's `fabric:recipe_sync`).

To build it, run `gradle build` with Java 25. The jar ends up in `build/libs`.

MIT licensed. The recipe transfer code is ported from JEI, which is also MIT licensed.
