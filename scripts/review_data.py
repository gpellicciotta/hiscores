"""The invented review dataset of Hiscores and its loader into the local review database.

``review-dataset.json`` holds one array per table, keyed by the column names of ``docs/specs/data-model-spec.md``.
Every time in it is relative to its ``export-time``: loading shifts all of them by the whole days between that time and
now, so recent data stays recent. The loader recreates the ``hiscores_review`` database in the local MariaDB container,
lets the server create the schema, inserts the rows with their file ids, and adds a fresh session for the review user.
The normal ``hiscores`` database is never touched.
"""

from __future__ import annotations

import copy
import json
import secrets
from collections.abc import Callable, Mapping
from datetime import UTC, datetime, timedelta
from pathlib import Path
from typing import Any

DATASET_FILE = Path(__file__).resolve().parent / "review-dataset.json"
FORMAT_VERSION = 1
REVIEW_DATABASE = "hiscores_review"
REVIEW_USER_EMAIL = "review@example.com"
EMAIL_DOMAIN = "@example.com"
SESSION_DAYS = 30
TIME_FORMAT = "%Y-%m-%dT%H:%M:%SZ"
SQL_TIME_FORMAT = "%Y-%m-%d %H:%M:%S"

# Parents come before their children, which is the insert order.
TABLES = ("users", "games", "scores", "notifications", "tokens")

COLUMNS: Mapping[str, tuple[str, ...]] = {
    "users": (
        "id", "auth-user-id", "name", "email", "realms", "timezone", "creation-time", "last-activity-time", "deletion-time",
    ),
    "games": (
        "id", "owner-user-id", "name", "description", "score-count", "creation-time", "last-update-time", "deletion-time",
        "revision",
    ),
    "scores": (
        "id", "game-id", "player-id", "player-name", "score", "achievement-time", "creation-time", "deletion-time",
        "deleted-by-user-id",
    ),
    "notifications": (
        "id", "user-id", "type", "source", "title", "message", "action-url", "creation-time", "read-time",
    ),
    "tokens": ("id", "type", "user-id", "secret", "data", "creation-time", "last-activity-time", "expiry-time"),
}  # fmt: skip

REQUIRED: Mapping[str, tuple[str, ...]] = {
    "users": ("id", "name", "email", "realms", "creation-time"),
    "games": ("id", "owner-user-id", "name", "score-count", "creation-time"),
    "scores": ("id", "game-id", "player-name", "score", "achievement-time", "creation-time"),
    "notifications": ("id", "user-id", "type", "source", "title", "message", "creation-time"),
    "tokens": ("id", "type", "creation-time"),
}

TIME_COLUMNS: Mapping[str, tuple[str, ...]] = {
    table: tuple(column for column in columns if column.endswith("-time")) for table, columns in COLUMNS.items()
}

# Each foreign key column and the table it refers to.
REFERENCES: Mapping[str, Mapping[str, str]] = {
    "games": {"owner-user-id": "users"},
    "scores": {"game-id": "games", "player-id": "users", "deleted-by-user-id": "users"},
    "notifications": {"user-id": "users"},
    "tokens": {"user-id": "users"},
}

NOTIFICATION_TYPES = ("info", "warning")
NOTIFICATION_SOURCES = ("score-submitted", "score-removed", "game-removed", "account-deletion-reminder")
# The file holds no session: the loader creates a fresh one at every start.
FILE_TOKEN_TYPES = ("add-score",)


class ReviewDataError(Exception):
    """The review database could not be loaded."""


class DatasetError(ReviewDataError, ValueError):
    """The review dataset is malformed or refers to rows it does not hold."""


def load_dataset(path: Path = DATASET_FILE) -> dict[str, Any]:
    """Read and check the dataset file.

    Raises:
        DatasetError: When the file is not JSON or fails the checks.
    """
    try:
        data = json.loads(Path(path).read_text(encoding="utf-8"))
    except (OSError, ValueError) as exc:
        raise DatasetError(f"Cannot read the review dataset {path}: {exc}") from exc
    check_dataset(data)
    return data


def parse_time(text: Any, where: str) -> datetime:
    """Parse a ``YYYY-MM-DDTHH:MM:SSZ`` time.

    Raises:
        DatasetError: When the text is not such a time.
    """
    try:
        return datetime.strptime(text, TIME_FORMAT).replace(tzinfo=UTC)
    except (TypeError, ValueError) as exc:
        raise DatasetError(f"{where}: {text!r} is not a time like 2026-12-12T12:00:00Z") from exc


def format_time(time: datetime) -> str:
    """Format a time as ``YYYY-MM-DDTHH:MM:SSZ`` in UTC."""
    return time.astimezone(UTC).strftime(TIME_FORMAT)


def check_dataset(data: Any) -> None:
    """Check the format, columns, times, ids, references, and emails of the dataset.

    Raises:
        DatasetError: At the first problem found.
    """
    if not isinstance(data, dict):
        raise DatasetError("The review dataset is not a JSON object")
    if data.get("format-version") != FORMAT_VERSION:
        raise DatasetError(f"format-version is {data.get('format-version')!r}, expected {FORMAT_VERSION}")
    parse_time(data.get("export-time"), "export-time")
    ids: dict[str, set[int]] = {}
    for table in TABLES:
        rows = data.get(table)
        if not isinstance(rows, list):
            raise DatasetError(f"{table} is missing or not an array")
        ids[table] = set()
        for row in rows:
            where = f"{table}[{row.get('id') if isinstance(row, dict) else '?'}]"
            if not isinstance(row, dict):
                raise DatasetError(f"{where} is not an object")
            unknown = sorted(set(row) - set(COLUMNS[table]))
            if unknown:
                raise DatasetError(f"{where} has unknown columns {unknown}")
            missing = [column for column in REQUIRED[table] if row.get(column) is None]
            if missing:
                raise DatasetError(f"{where} lacks {missing}")
            if not isinstance(row["id"], int) or row["id"] in ids[table]:
                raise DatasetError(f"{where} has no unique integer id")
            ids[table].add(row["id"])
            for column in TIME_COLUMNS[table]:
                if row.get(column) is not None:
                    parse_time(row[column], f"{where}.{column}")
    for table, references in REFERENCES.items():
        for row in data[table]:
            for column, parent in references.items():
                if row.get(column) is not None and row[column] not in ids[parent]:
                    raise DatasetError(f"{table}[{row['id']}].{column} refers to no row of {parent}: {row[column]}")
    _check_values(data, ids)


def _check_values(data: dict[str, Any], ids: Mapping[str, set[int]]) -> None:
    emails = [user["email"] for user in data["users"]]
    for email in emails:
        if not isinstance(email, str) or not email.endswith(EMAIL_DOMAIN):
            raise DatasetError(f"users: {email!r} is no invented {EMAIL_DOMAIN} address")
    if len(set(emails)) != len(emails):
        raise DatasetError("users: emails are not unique")
    reviewers = [user for user in data["users"] if user["email"] == REVIEW_USER_EMAIL]
    if len(reviewers) != 1 or "admin" not in reviewers[0]["realms"] or reviewers[0].get("deletion-time"):
        raise DatasetError(f"users: the dataset needs one active admin {REVIEW_USER_EMAIL}")
    names = [game["name"] for game in data["games"]]
    if len(set(names)) != len(names):
        raise DatasetError("games: names are not unique")
    for game in data["games"]:
        if not 3 <= game["score-count"] <= 1000:
            raise DatasetError(f"games[{game['id']}].score-count is outside 3 to 1000")
    for row in data["notifications"]:
        if row["type"] not in NOTIFICATION_TYPES or row["source"] not in NOTIFICATION_SOURCES:
            raise DatasetError(f"notifications[{row['id']}] has an unknown type or source")
    for token in data["tokens"]:
        if token["type"] not in FILE_TOKEN_TYPES:
            raise DatasetError(f"tokens[{token['id']}] is a {token['type']!r} token; the file holds only add-score tokens")
        game_id = token.get("data", {}).get("game-id") if isinstance(token.get("data"), dict) else None
        if game_id not in ids["games"] or not token.get("secret"):
            raise DatasetError(f"tokens[{token['id']}] needs a secret and data with the game-id of a game")


def review_user_id(data: Mapping[str, Any]) -> int:
    """Return the id of the review user."""
    return next(user["id"] for user in data["users"] if user["email"] == REVIEW_USER_EMAIL)


def shift_days(export_time: str, now: datetime) -> int:
    """Return the whole days, rounded, from the export time to now."""
    return round((now - parse_time(export_time, "export-time")) / timedelta(days=1))


def shift_dataset(data: Mapping[str, Any], now: datetime) -> dict[str, Any]:
    """Return a copy of the dataset with every time moved by the whole days from its export time to now."""
    shifted = copy.deepcopy(dict(data))
    delta = timedelta(days=shift_days(data["export-time"], now))
    if not delta:
        return shifted
    shifted["export-time"] = format_time(parse_time(data["export-time"], "export-time") + delta)
    for table in TABLES:
        for row in shifted[table]:
            for column in TIME_COLUMNS[table]:
                if row.get(column) is not None:
                    row[column] = format_time(parse_time(row[column], column) + delta)
    return shifted


def sql_literal(value: Any) -> str:
    """Return a MariaDB literal: NULL, a number, or a quoted string; lists and objects become JSON text."""
    if value is None:
        return "NULL"
    if isinstance(value, bool):
        return "1" if value else "0"
    if isinstance(value, int):
        return str(value)
    if isinstance(value, list | dict):
        value = json.dumps(value, separators=(",", ":"), ensure_ascii=False)
    text = str(value).replace("\\", "\\\\").replace("'", "''").replace("\n", "\\n").replace("\r", "\\r")
    return f"'{text}'"


def _sql_value(column: str, value: Any) -> str:
    if column.endswith("-time") and value is not None:
        return sql_literal(parse_time(value, column).strftime(SQL_TIME_FORMAT))
    return sql_literal(value)


def build_sql(data: Mapping[str, Any]) -> str:
    """Return the statements that insert the dataset, parents first, keeping the ids of the file."""
    lines = ["SET NAMES utf8mb4;", "SET time_zone = '+00:00';"]
    for table in TABLES:
        for row in data[table]:
            columns = [column for column in COLUMNS[table] if column in row]
            names = ", ".join(f"`{column}`" for column in columns)
            values = ", ".join(_sql_value(column, row[column]) for column in columns)
            lines.append(f"INSERT INTO `{table}` ({names}) VALUES ({values});")
    return "\n".join(lines) + "\n"


def session_sql(user_id: int, secret: str, now: datetime) -> str:
    """Return the statement that inserts a session of the user that expires in 30 days."""
    created = now.astimezone(UTC).strftime(SQL_TIME_FORMAT)
    expiry = (now + timedelta(days=SESSION_DAYS)).astimezone(UTC).strftime(SQL_TIME_FORMAT)
    return (
        "INSERT INTO `tokens` (`type`, `user-id`, `secret`, `creation-time`, `last-activity-time`, `expiry-time`) "
        f"VALUES ('session', {int(user_id)}, {sql_literal(secret)}, '{created}', '{created}', '{expiry}');\n"
    )


def recreate_database_sql(user: str) -> str:
    """Return the statements that drop and recreate the review database and grant the application user access."""
    return (
        f"DROP DATABASE IF EXISTS `{REVIEW_DATABASE}`;\n"
        f"CREATE DATABASE `{REVIEW_DATABASE}` CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;\n"
        f"GRANT ALL PRIVILEGES ON `{REVIEW_DATABASE}`.* TO {sql_literal(user)}@'%';\n"
        "FLUSH PRIVILEGES;\n"
    )


def load_review_database(
    services,
    dataset: Path = DATASET_FILE,
    *,
    upgrade: Callable[[], int],
    now: datetime | None = None,
    db_port: int | None = None,
) -> str:
    """Load the dataset into the review database of the local container and return a fresh review session token.

    Steps: start the container, recreate the database as root, let ``upgrade`` create the schema, insert the shifted
    dataset and a new 30-day session of the review user.

    Raises:
        ReviewDataError: When the dataset is broken or a step fails.
    """
    data = load_dataset(dataset)
    now = now or datetime.now(UTC)
    start = services.db_start() if db_port is None else services.db_start(port=db_port)
    if start != 0:
        raise ReviewDataError("The local MariaDB container did not start.")
    settings = services.ensure_env_file()
    if services.mariadb_exec(recreate_database_sql(settings["MARIADB_USER"])) != 0:
        raise ReviewDataError(f"Could not recreate the {REVIEW_DATABASE} database.")
    if upgrade() != 0:
        raise ReviewDataError(f"The server could not create the schema of {REVIEW_DATABASE}.")
    token = secrets.token_urlsafe(32)
    script = build_sql(shift_dataset(data, now)) + session_sql(review_user_id(data), token, now)
    if services.mariadb_exec(script, database=REVIEW_DATABASE) != 0:
        raise ReviewDataError(f"Could not load the review dataset into {REVIEW_DATABASE}.")
    return token
