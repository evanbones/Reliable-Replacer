### Fixed

- An `item_replacements` entry without a `match_id` or `replace_id` no longer crashes worldgen.
- Numerous performance improvements.
- Worldgen and retrogen are much faster with rules that can't apply to a chunk, such as `minecraft:air` rules.