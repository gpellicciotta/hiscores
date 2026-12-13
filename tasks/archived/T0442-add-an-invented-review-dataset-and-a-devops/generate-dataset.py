"""One-off generator of scripts/review-dataset.json for T0442; every value is invented.

Usage: python generate-dataset.py {{output-file}}
"""

import json
import sys
from datetime import UTC, datetime, timedelta

EXPORT = datetime(2026, 12, 12, 12, 0, 0, tzinfo=UTC)


def at(days=0, hours=0, minutes=0):
    """Return the time that lies the given span before the export time."""
    return (EXPORT - timedelta(days=days, hours=hours, minutes=minutes)).strftime("%Y-%m-%dT%H:%M:%SZ")


def later(days=0, hours=0):
    return (EXPORT + timedelta(days=days, hours=hours)).strftime("%Y-%m-%dT%H:%M:%SZ")


REVIEW, SAM, ALEX, JAMIE = 1, 2, 3, 4
NAMES = {REVIEW: "Review User", SAM: "Sam Sample", ALEX: "Alex Example", JAMIE: "Jamie Placeholder"}

users = [
    {"id": REVIEW, "name": "Review User", "email": "review@example.com", "realms": ["owner", "admin"], "timezone": "UTC",
     "creation-time": at(70), "last-activity-time": at(hours=1)},
    {"id": SAM, "name": "Sam Sample", "email": "sam.sample@example.com", "realms": ["owner"], "timezone": "UTC",
     "creation-time": at(65), "last-activity-time": at(2)},
    {"id": ALEX, "name": "Alex Example", "email": "alex.example@example.com", "realms": ["owner"], "timezone": "UTC",
     "creation-time": at(60), "last-activity-time": at(4)},
    {"id": JAMIE, "name": "Jamie Placeholder", "email": "jamie.placeholder@example.com", "realms": ["owner"],
     "timezone": "UTC", "creation-time": at(58), "last-activity-time": at(10), "deletion-time": at(10)},
]

LONG = (
    "A relaxed evening of tabletop classics, scored across every round of the night. "
    "Each player adds the points of all games played, from quick card rounds to the long strategy game that closes "
    "the evening. Ties are common, so the leaderboard shows who reached the score first. "
    "Bring snacks, keep the score sheet tidy, and enter the final total before everyone goes home."
)

games = [
    {"id": 1, "owner-user-id": REVIEW, "name": "Tetromino Sprint", "description": "Clear forty lines as fast as you can.",
     "score-count": 10, "creation-time": at(56), "last-update-time": at(20), "revision": 3},
    {"id": 2, "owner-user-id": REVIEW, "name": "Board Night", "description": LONG, "score-count": 25,
     "creation-time": at(54), "last-update-time": at(54), "revision": 1},
    {"id": 3, "owner-user-id": REVIEW, "name": "Puzzle Marathon", "description": "A thousand puzzles, one long leaderboard.",
     "score-count": 1000, "creation-time": at(50), "last-update-time": at(50), "revision": 1},
    {"id": 4, "owner-user-id": REVIEW, "name": "Quick Draw", "description": "Only the top three count.", "score-count": 3,
     "creation-time": at(45), "last-update-time": at(30), "revision": 2},
    {"id": 5, "owner-user-id": REVIEW, "name": "Orbit Runner", "description": "New game, waiting for its first score.",
     "score-count": 25, "creation-time": at(3), "last-update-time": at(3), "revision": 1},
    {"id": 6, "owner-user-id": REVIEW, "name": "Pinball Practice", "score-count": 25, "creation-time": at(40),
     "last-update-time": at(40), "revision": 1},
    {"id": 7, "owner-user-id": REVIEW, "name": "Retro Racer", "description": "Lap times turned into points.",
     "score-count": 25, "creation-time": at(48), "last-update-time": at(1), "deletion-time": at(1), "revision": 2},
    {"id": 8, "owner-user-id": SAM, "name": "Word Ladder", "description": "Climb from one word to another.",
     "score-count": 25, "creation-time": at(52), "last-update-time": at(52), "revision": 1},
    {"id": 9, "owner-user-id": SAM, "name": "Space Miners", "description": "Mine asteroids before the fuel runs out.",
     "score-count": 50, "creation-time": at(47), "last-update-time": at(47), "revision": 1},
    {"id": 10, "owner-user-id": ALEX, "name": "Kart Cup", "description": "Four tracks, one cup.", "score-count": 25,
     "creation-time": at(44), "last-update-time": at(44), "revision": 1},
]

scores = []


def score(game, who, value, days, hours=0, deleted=None, deleted_by=None):
    """Add a score; `who` is a user id for a signed-in player or a name for a guest."""
    player = who if isinstance(who, int) else None
    row = {"id": len(scores) + 1, "game-id": game, "player-id": player,
           "player-name": NAMES[who] if player else who, "score": value,
           "achievement-time": at(days, hours), "creation-time": at(days, hours, -4)}
    if deleted is not None:
        row["deletion-time"] = at(deleted)
        row["deleted-by-user-id"] = deleted_by
    scores.append(row)


# Tetromino Sprint: full at 10, plus two deleted entries.
for who, value, days in [(SAM, 98400, 2), ("Guest Gina", 91200, 6), (REVIEW, 88750, 9), ("Pat Player", 80300, 13),
                         (ALEX, 77000, 17), ("Robin Rookie", 65400, 22), ("Casey Casual", 60150, 27),
                         ("Morgan Mock", 52000, 33), ("Taylor Tester", 47300, 41), ("Guest Gina", 41000, 50)]:
    score(1, who, value, days, hours=3)
score(1, "Typo Entry", 999999, 2, deleted=1, deleted_by=REVIEW)
score(1, "Test Entry", 123, 18, deleted=15, deleted_by=REVIEW)
# Board Night: tied scores, ordered by the earlier achievement.
for who, value, days in [("Pat Player", 1250, 2), (REVIEW, 1180, 8), (SAM, 980, 15), ("Guest Gina", 980, 11),
                         ("Robin Rookie", 975, 20), (ALEX, 720, 31)]:
    score(2, who, value, days, hours=5)
score(2, "Casey Casual", 15, 35, deleted=15, deleted_by=REVIEW)
# Puzzle Marathon: room for 1000 scores.
for who, value, days in [("Guest Gina", 3400, 6), (REVIEW, 3150, 12), (SAM, 2980, 19), ("Morgan Mock", 2500, 24),
                         ("Taylor Tester", 2210, 29), (ALEX, 1990, 36), ("Robin Rookie", 1500, 43), ("Pat Player", 990, 53)]:
    score(3, who, value, days, hours=7)
# Quick Draw: three places, with a tie.
for who, value, days in [(SAM, 12, 4), ("Casey Casual", 11, 9), (REVIEW, 11, 14)]:
    score(4, who, value, days, hours=2)
# Pinball Practice.
for who, value, days in [(REVIEW, 1840000, 1), ("Pat Player", 1520000, 7), (SAM, 1210500, 16), ("Guest Gina", 990000, 25),
                         ("Robin Rookie", 450000, 38)]:
    score(6, who, value, days, hours=9)
# Retro Racer, in the recycle bin with its scores.
for who, value, days in [(REVIEW, 5120, 10), (SAM, 4870, 21), ("Taylor Tester", 3300, 30)]:
    score(7, who, value, days, hours=4)
# Word Ladder of Sam, with scores of the reviewer, one of them deleted by the reviewer.
for who, value, days in [(REVIEW, 4200, 3), (SAM, 3900, 10), ("Guest Gina", 3100, 26)]:
    score(8, who, value, days, hours=6)
score(8, REVIEW, 2500, 34, deleted=29, deleted_by=REVIEW)
# Space Miners of Sam.
for who, value, days in [(REVIEW, 15300, 5), (SAM, 14100, 12), (ALEX, 9800, 23)]:
    score(9, who, value, days, hours=8)
# Kart Cup of Alex, with a score of the deleted account.
for who, value, days in [(JAMIE, 330, 28), (SAM, 310, 19), (REVIEW, 290, 8), ("Robin Rookie", 205, 46)]:
    score(10, who, value, days, hours=1)

notifications = [
    {"id": 1, "user-id": REVIEW, "type": "info", "source": "score-submitted", "title": "New scores on Tetromino Sprint",
     "message": "4 new scores on Tetromino Sprint.", "action-url": "/#/games/1", "creation-time": at(hours=3)},
    {"id": 2, "user-id": REVIEW, "type": "warning", "source": "game-removed", "title": "Game moved to the recycle bin",
     "message": "An administrator moved your game Retro Racer to the recycle bin.", "action-url": "/#/bin",
     "creation-time": at(1)},
    {"id": 3, "user-id": REVIEW, "type": "info", "source": "score-submitted", "title": "New score on Board Night",
     "message": "Pat Player scored 1,250 and took rank 1.", "action-url": "/#/games/2", "creation-time": at(2),
     "read-time": at(1, 20)},
    {"id": 4, "user-id": REVIEW, "type": "info", "source": "score-submitted", "title": "New score on Puzzle Marathon",
     "message": "Guest Gina scored 3,400 and took rank 1.", "action-url": "/#/games/3", "creation-time": at(6),
     "read-time": at(5)},
    {"id": 5, "user-id": REVIEW, "type": "warning", "source": "account-deletion-reminder",
     "title": "Account deletion in 15 days", "message": "Your account is deleted in 15 days. Restore it in Account.",
     "action-url": "/#/account/pending-deletion", "creation-time": at(20), "read-time": at(19)},
    {"id": 6, "user-id": REVIEW, "type": "warning", "source": "score-removed", "title": "Score removed",
     "message": "Your score of 2,500 on Word Ladder was moved to the recycle bin.", "creation-time": at(29),
     "read-time": at(28)},
    {"id": 7, "user-id": SAM, "type": "info", "source": "score-submitted", "title": "New score on Word Ladder",
     "message": "Review User scored 4,200 and took rank 1.", "action-url": "/#/games/8", "creation-time": at(3)},
]

tokens = [
    {"id": 1, "type": "add-score", "secret": "review-dataset-sharing-token-tetromino-sprint-not-a-secret",
     "data": {"game-id": 1}, "creation-time": at(5), "last-activity-time": at(1), "expiry-time": later(25)},
]

dataset = {"format-version": 1, "export-time": at(), "users": users, "games": games, "scores": scores,
           "notifications": notifications, "tokens": tokens}

with open(sys.argv[1], "w", encoding="utf-8", newline="\n") as stream:
    json.dump(dataset, stream, indent=2, ensure_ascii=False)
    stream.write("\n")
