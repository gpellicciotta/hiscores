-- Hiscores MariaDB schema, created from scratch; see docs/specs/data-model-spec.md.
-- Every statement carries a '-- <X.Y>' tag, runs more than once without harm, and never names the database.

-- <0.1> Setting the character set
/*!50503 SET NAMES utf8mb4 */;

-- <0.1> Creating table `versions`
CREATE TABLE IF NOT EXISTS `versions` (
  `version`           VARCHAR(50)  NOT NULL,
  `major-version`     INT          NOT NULL,
  `minor-version`     INT          NOT NULL,
  `patch-version`     INT          NOT NULL,
  `label`             VARCHAR(50)  NULL,
  `info`              VARCHAR(1000) NULL,
  `installation-time` TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `deletion-time`     TIMESTAMP    NULL,
  PRIMARY KEY (`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- <0.1> Creating table `users`
CREATE TABLE IF NOT EXISTS `users` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT,
  `auth-user-id`       BIGINT       NULL,
  `name`               VARCHAR(250) NOT NULL,
  `email`              VARCHAR(250) NOT NULL,
  `realms`             LONGTEXT     NULL,
  `timezone`           VARCHAR(64)  NOT NULL DEFAULT 'UTC',
  `creation-time`      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last-activity-time` TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deletion-time`      TIMESTAMP    NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `users-auth-user-id` (`auth-user-id`),
  UNIQUE KEY `users-email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- <0.1> Creating table `tokens`
CREATE TABLE IF NOT EXISTS `tokens` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT,
  `type`               ENUM('session', 'one-time-code', 'add-score') NOT NULL,
  `user-id`            BIGINT       NULL,
  `secret`             VARCHAR(100) NULL,
  `data`               LONGTEXT     NULL,
  `creation-time`      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last-activity-time` TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `expiry-time`        TIMESTAMP    NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `tokens-secret` (`secret`),
  KEY `tokens-user-id` (`user-id`),
  CONSTRAINT `tokens-user-fk` FOREIGN KEY (`user-id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- <0.1> Creating table `games`
CREATE TABLE IF NOT EXISTS `games` (
  `id`               BIGINT        NOT NULL AUTO_INCREMENT,
  `owner-user-id`    BIGINT        NOT NULL,
  `name`             VARCHAR(100)  NOT NULL,
  `description`      VARCHAR(1000) NULL,
  `score-count`      INT           NOT NULL DEFAULT 25,
  `creation-time`    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last-update-time` TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deletion-time`    TIMESTAMP     NULL,
  `revision`         INT           NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  UNIQUE KEY `games-name` (`name`),
  KEY `games-owner-user-id` (`owner-user-id`),
  CONSTRAINT `games-score-count-range` CHECK (`score-count` BETWEEN 3 AND 1000),
  CONSTRAINT `games-owner-fk` FOREIGN KEY (`owner-user-id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- <0.1> Creating table `scores`
CREATE TABLE IF NOT EXISTS `scores` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT,
  `game-id`            BIGINT       NOT NULL,
  `player-id`          BIGINT       NULL,
  `player-name`        VARCHAR(250) NOT NULL,
  `score`              BIGINT       NOT NULL,
  `achievement-time`   TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `creation-time`      TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `deletion-time`      TIMESTAMP    NULL,
  `deleted-by-user-id` BIGINT       NULL,
  PRIMARY KEY (`id`),
  KEY `scores-ranking` (`game-id`, `score`, `achievement-time`, `creation-time`),
  KEY `scores-player-id` (`player-id`),
  KEY `scores-deleted-by-user-id` (`deleted-by-user-id`),
  CONSTRAINT `scores-game-fk` FOREIGN KEY (`game-id`) REFERENCES `games` (`id`) ON DELETE CASCADE,
  CONSTRAINT `scores-player-fk` FOREIGN KEY (`player-id`) REFERENCES `users` (`id`) ON DELETE SET NULL,
  CONSTRAINT `scores-deleted-by-fk` FOREIGN KEY (`deleted-by-user-id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- <0.1> Creating table `notifications`
CREATE TABLE IF NOT EXISTS `notifications` (
  `id`            BIGINT        NOT NULL AUTO_INCREMENT,
  `user-id`       BIGINT        NOT NULL,
  `type`          ENUM('info', 'warning') NOT NULL,
  `source`        ENUM('score-submitted', 'score-removed', 'game-removed', 'account-deletion-reminder') NOT NULL,
  `title`         VARCHAR(250)  NOT NULL,
  `message`       VARCHAR(1000) NOT NULL,
  `action-url`    VARCHAR(250)  NULL,
  `creation-time` TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `read-time`     TIMESTAMP     NULL,
  PRIMARY KEY (`id`),
  KEY `notifications-user-id` (`user-id`, `creation-time`, `id`),
  CONSTRAINT `notifications-user-fk` FOREIGN KEY (`user-id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- <0.2> Retiring other versions
UPDATE `versions` SET `deletion-time` = CURRENT_TIMESTAMP WHERE `version` NOT IN ('0.2.0') AND `deletion-time` IS NULL;

-- <0.2> Recording version 0.2.0
INSERT IGNORE INTO `versions` (`version`, `major-version`, `minor-version`, `patch-version`, `label`, `info`)
VALUES ('0.2.0', 0, 2, 0, NULL, '["Record the deleting user on soft-deleted scores"]');
