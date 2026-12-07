# 1.1.2+1.21.11
## Added:
- Full compatibility for 1.21.1-1.21.11
---
# 1.1.2+1.21.10
- Updated to 1.21.10
---
# 1.1.2+1.21.9
- Updated to 1.21.9
---
# 1.1.2+1.21.8
- Updated to 1.21.8
---
# 1.1.2+1.21.7
## Added:
- Updated to 1.21.7
---
# 1.1.2+1.21.6
## Added:
- Updated to 1.21.6
---
# 1.1.2+1.21.5
## Added:
- Updated to 1.21.5
---
# 1.1.2+1.21.4
## Added:
- Updated to 1.21.4
---
# 1.1.2+1.21.3
## Added:
- Updated to 1.21.3
---
# 1.1.2+1.21.2
## Added:
- Updated to 1.21.2
---
# 1.1.1+1.21.1
## Added:
- Expanded the variables that the datapack can modify. Check the [README](https://github.com/Herobrot/scalingdifficulty/blob/1.21/README.md#datapacks)
## Fixed:
- Crash when using HUD Overlay and having a 0 value in datapack making a division per 0.
---
# 1.1.0+1.21.1
## Added:
- Port of the Zone feature from original mod
  - Added a visual render debug for the zones
  - Added an event when entering a Zone
- Added Hero's Levels compat
## Fixed:
- Fixed not applying the config in-game because it was necessary a /reload
## Changed:
- From the port, the commands now have a list of suggestions when trying to remove a zone
- Internal differences, same feature
---
# 1.0.3
## Added:
- Rework of the extra loot
## Fixed
- Fixed loot where the loot doesn't increase ([#3](https://github.com/Herobrot/scalingdifficulty/issues/3))
## Changed
- Changed the config. Please change on your side (or delete the config before initializing the game)
  - `chanceForEachItem` deleted
  - `maxLootChance` -> `maxRollsPerDeath` Now works like a cap for extra loot on mobs drops
  - `moreLootChance` -> `lootRollsFactor` The initial factor for extra loot. If 2.0 and `maxFactorHealth` is 3.0x, then you get 6 times loot on max level mob 
--- 
# 1.0.2
## Added:
- Added devMode config
## Fixed:
- Fixed Non-stackable items ([#1](https://github.com/Herobrot/scalingdifficulty/issues/1))
## Changed:
- Refactor code for better readability
- Optimize a bit the code
- The command "/sddiag" now appears only if devMode is `true`
---
# 1.0.1
## Added:
- Levelplate compat
- Added command `sddiag` to check the lootDropChance increase
## Fixed:
- Fixed boss config not applied
- Fixed time using gameTime and not dayTime, making the server not change difficulty with time commands
## Changed:
- Boosted drop chance
- HUD Debug in time now using minutes
---
# 1.0.0
## Added:
- Initial release
## Fixed:
- Fixed bugs related to CarryOn and NBT copy-paste (bees entering and exiting bee nest)
## Changed:
- Comparing to the Fabric version, the id of the mod now is `scalingdifficulty`
- Added a better HUD Debug