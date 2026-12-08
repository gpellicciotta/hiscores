-- Hiscores MariaDB drop script: removes every table, dependent tables first; see docs/specs/data-model-spec.md.

-- <0.1> Dropping table `notifications`
DROP TABLE IF EXISTS `notifications`;

-- <0.1> Dropping table `scores`
DROP TABLE IF EXISTS `scores`;

-- <0.1> Dropping table `games`
DROP TABLE IF EXISTS `games`;

-- <0.1> Dropping table `tokens`
DROP TABLE IF EXISTS `tokens`;

-- <0.1> Dropping table `users`
DROP TABLE IF EXISTS `users`;

-- <0.1> Dropping table `versions`
DROP TABLE IF EXISTS `versions`;
