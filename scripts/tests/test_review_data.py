import copy
import json
import re
from datetime import UTC, datetime, timedelta

import pytest

import review_data
from local_services import LocalServices
from review_data import DATASET_FILE, REVIEW_DATABASE, REVIEW_USER_EMAIL, DatasetError


@pytest.fixture(scope="module")
def dataset():
    return review_data.load_dataset(DATASET_FILE)


def review_user(data):
    return next(user for user in data["users"] if user["email"] == REVIEW_USER_EMAIL)


def parse(text):
    return datetime.strptime(text, "%Y-%m-%dT%H:%M:%SZ").replace(tzinfo=UTC)


# The dataset


def test_the_dataset_passes_the_loader_checks(dataset):
    review_data.check_dataset(dataset)

    assert dataset["format-version"] == review_data.FORMAT_VERSION
    assert set(review_data.TABLES) <= set(dataset)


def test_the_dataset_holds_no_email_outside_example_com(dataset):
    text = DATASET_FILE.read_text(encoding="utf-8")

    emails = re.findall(r"[\w.+-]+@[\w-]+(?:\.[\w-]+)+", text)
    assert emails
    assert all(email.endswith("@example.com") for email in emails)


def test_the_review_user_owns_and_administers(dataset):
    user = review_user(dataset)

    assert user["realms"] == ["owner", "admin"]
    others = [row for row in dataset["users"] if row["id"] != user["id"]]
    assert len(others) >= 2
    assert any(row.get("deletion-time") for row in others)


def test_the_games_cover_every_listed_case(dataset):
    me = review_user(dataset)["id"]
    games = dataset["games"]
    scores = [score for score in dataset["scores"] if not score.get("deletion-time")]
    mine = [game for game in games if game["owner-user-id"] == me and not game.get("deletion-time")]

    assert len(mine) >= 6
    assert any(len(game.get("description") or "") >= 200 for game in mine)
    assert {3, 1000} <= {game["score-count"] for game in mine}

    def kept(game):
        return [score for score in scores if score["game-id"] == game["id"]]

    assert any(len(kept(game)) == game["score-count"] for game in games), "a full leaderboard"
    assert any(len(kept(game)) == 0 for game in mine), "a game without scores"
    assert any(len({score["score"] for score in kept(game)}) < len(kept(game)) for game in games), "a game with tied scores"
    others = [game for game in games if game["owner-user-id"] != me]
    played = {score["game-id"] for score in scores if score.get("player-id") == me}
    assert sum(1 for game in others if game["id"] in played) >= 2


def test_the_scores_come_from_players_and_guests_over_eight_weeks(dataset):
    export = parse(dataset["export-time"])
    scores = dataset["scores"]

    assert any(score.get("player-id") for score in scores)
    assert any(score.get("player-id") is None for score in scores)
    times = [parse(score["achievement-time"]) for score in scores]
    assert all(export - timedelta(weeks=8) <= time <= export for time in times)
    assert max(times) - min(times) >= timedelta(weeks=6)


def test_the_recycle_bin_holds_a_game_and_scores_deleted_1_15_and_29_days_ago(dataset):
    export = parse(dataset["export-time"])
    me = review_user(dataset)["id"]

    assert any(game.get("deletion-time") and game["owner-user-id"] == me for game in dataset["games"])
    ages = {
        (export - parse(score["deletion-time"])).days
        for score in dataset["scores"]
        if score.get("deletion-time") and score.get("deleted-by-user-id") == me
    }
    assert {1, 15, 29} <= ages


def test_the_notifications_cover_read_unread_every_source_and_a_merged_message(dataset):
    me = review_user(dataset)["id"]
    mine = [row for row in dataset["notifications"] if row["user-id"] == me]

    assert {row["source"] for row in mine} == set(review_data.NOTIFICATION_SOURCES)
    assert any(row.get("read-time") for row in mine)
    assert any(not row.get("read-time") for row in mine)
    assert any(row["source"] == "score-submitted" and re.match(r"^\d+ new scores on ", row["message"]) for row in mine)


def test_the_dataset_holds_one_add_score_token_with_an_expiry_and_no_session(dataset):
    tokens = dataset["tokens"]
    add_score = [token for token in tokens if token["type"] == "add-score"]

    assert len(add_score) >= 1
    assert all(token.get("expiry-time") for token in add_score)
    assert {token["data"]["game-id"] for token in add_score} <= {game["id"] for game in dataset["games"]}
    assert not any(token["type"] == "session" for token in tokens)


# The checks


def broken(dataset, change):
    data = copy.deepcopy(dataset)
    change(data)
    return data


@pytest.mark.parametrize(
    "change",
    [
        lambda data: data.update({"format-version": 99}),
        lambda data: data.pop("games"),
        lambda data: data["users"][1].update({"email": "someone@real-mail.test"}),
        lambda data: data["games"][0].update({"owner-user-id": 9999}),
        lambda data: data["scores"][0].update({"game-id": 9999}),
        lambda data: data["games"][1].update({"id": data["games"][0]["id"]}),
        lambda data: data["games"][0].update({"no-such-column": 1}),
        lambda data: data["games"][0].pop("name"),
        lambda data: data["scores"][0].update({"achievement-time": "yesterday"}),
        lambda data: data["tokens"].append({"id": 999, "type": "session", "user-id": 1, "secret": "x"}),
        lambda data: data["users"].remove(review_user(data)),
    ],
)
def test_the_checks_refuse_a_broken_dataset(dataset, change):
    with pytest.raises(DatasetError):
        review_data.check_dataset(broken(dataset, change))


# Time shifting


def all_times(data):
    return [
        (table, row["id"], column, parse(row[column]))
        for table in review_data.TABLES
        for row in data[table]
        for column in review_data.TIME_COLUMNS[table]
        if row.get(column)
    ]


def test_shifting_moves_every_time_by_whole_days_and_keeps_their_order(dataset):
    now = parse(dataset["export-time"]) + timedelta(days=40, hours=13)

    shifted = review_data.shift_dataset(dataset, now)

    before, after = all_times(dataset), all_times(shifted)
    assert len(before) == len(after) > 0
    for (_, _, _, old), (_, _, _, new) in zip(before, after, strict=True):
        assert new - old == timedelta(days=41)
    order = sorted(range(len(before)), key=lambda index: before[index][3])
    assert order == sorted(range(len(after)), key=lambda index: after[index][3])
    assert parse(shifted["export-time"]) - parse(dataset["export-time"]) == timedelta(days=41)


def test_a_fresh_anchor_shifts_by_zero(dataset):
    now = parse(dataset["export-time"]) + timedelta(hours=3)

    assert review_data.shift_days(dataset["export-time"], now) == 0
    assert review_data.shift_dataset(dataset, now) == dataset


def test_shifting_leaves_the_input_untouched(dataset):
    original = copy.deepcopy(dataset)

    review_data.shift_dataset(dataset, parse(dataset["export-time"]) + timedelta(days=5))

    assert dataset == original


# SQL


def inserted_ids(sql, table):
    return [int(match) for match in re.findall(rf"INSERT INTO `{table}` \([^)]*\) VALUES \((\d+),", sql)]


def test_the_sql_keeps_the_file_ids(dataset):
    sql = review_data.build_sql(dataset)

    for table in review_data.TABLES:
        assert inserted_ids(sql, table) == [row["id"] for row in dataset[table]]


def test_the_sql_inserts_parents_before_children(dataset):
    sql = review_data.build_sql(dataset)

    first = {table: sql.index(f"INSERT INTO `{table}`") for table in review_data.TABLES}
    assert first["users"] < first["games"] < first["scores"]
    assert first["users"] < first["notifications"]
    assert first["games"] < first["tokens"]


def test_the_sql_runs_in_utc_and_stores_json_columns_as_text(dataset):
    sql = review_data.build_sql(dataset)

    assert "SET time_zone = '+00:00';" in sql
    assert '\'["owner","admin"]\'' in sql
    assert re.search(r"'\{\"game-id\":\d+\}'", sql)
    assert re.search(r"'\d{4}-\d\d-\d\d \d\d:\d\d:\d\d'", sql)


def test_sql_literals_escape_quotes_and_backslashes():
    assert review_data.sql_literal("It's a \\ test") == "'It''s a \\\\ test'"
    assert review_data.sql_literal(None) == "NULL"
    assert review_data.sql_literal(42) == "42"


def test_the_session_sql_inserts_a_30_day_session_for_the_review_user(dataset):
    now = datetime(2027, 3, 1, 8, 30, tzinfo=UTC)

    sql = review_data.session_sql(review_user(dataset)["id"], "s3cret-value", now)

    assert sql.startswith("INSERT INTO `tokens`")
    assert "'session'" in sql and "'s3cret-value'" in sql
    assert "'2027-03-01 08:30:00'" in sql and "'2027-03-31 08:30:00'" in sql


# Loading into the container


class Recorder:
    """Fake runner and query that record argv lists and the keyword arguments of each call."""

    def __init__(self, fail_on=None):
        self.commands = []
        self.fail_on = fail_on

    def run(self, argv, **kwargs):
        self.commands.append((list(map(str, argv)), kwargs))
        joined = " ".join(map(str, argv)) + " " + str(kwargs.get("input", b"")[:200])
        return 1 if self.fail_on and self.fail_on in joined else 0

    def query(self, argv, **kwargs):
        return 0, "running"


def services(tmp_path, recorder):
    return LocalServices(tmp_path, runner=recorder.run, query=recorder.query, which=lambda name: "docker", sleep=lambda s: None)


def test_loading_recreates_the_review_database_upgrades_it_and_inserts_the_dataset_with_a_session(tmp_path, dataset):
    recorder = Recorder()
    upgraded = []
    local = services(tmp_path, recorder)
    root_password = local.ensure_env_file()["MARIADB_ROOT_PASSWORD"]

    token = review_data.load_review_database(
        local, DATASET_FILE, upgrade=lambda: upgraded.append(len(recorder.commands)) or 0, now=datetime.now(UTC)
    )

    assert re.fullmatch(r"[A-Za-z0-9_-]{43}", token)
    execs = [(argv, kwargs) for argv, kwargs in recorder.commands if argv[1] == "exec"]
    assert len(execs) == 2
    recreate, load = execs
    assert recreate[0] == ["docker", "exec", "-i", "-e", "MYSQL_PWD", "hiscores-mariadb", "mariadb", "-uroot"]
    recreate_sql = recreate[1]["input"].decode("utf-8")
    assert f"DROP DATABASE IF EXISTS `{REVIEW_DATABASE}`" in recreate_sql
    assert f"CREATE DATABASE `{REVIEW_DATABASE}`" in recreate_sql
    assert f"GRANT ALL PRIVILEGES ON `{REVIEW_DATABASE}`.* TO 'hiscores'@'%'" in recreate_sql
    assert upgraded == [1], "the schema is created after the database and before the data"
    assert load[0] == ["docker", "exec", "-i", "-e", "MYSQL_PWD", "hiscores-mariadb", "mariadb", "-uroot", REVIEW_DATABASE]
    load_sql = load[1]["input"].decode("utf-8")
    assert "INSERT INTO `games`" in load_sql
    assert f"'{token}'" in load_sql
    for argv, kwargs in execs:
        assert root_password not in " ".join(argv)
        assert "MYSQL_PWD" in argv
        assert kwargs["env"]["MYSQL_PWD"] == root_password


def test_loading_never_touches_the_normal_database(tmp_path):
    recorder = Recorder()

    review_data.load_review_database(services(tmp_path, recorder), DATASET_FILE, upgrade=lambda: 0)

    for argv, kwargs in recorder.commands:
        text = " ".join(argv) + kwargs.get("input", b"").decode("utf-8")
        assert not re.search(r"`hiscores`(?!_)", text)
        assert argv[-1] != "hiscores"


@pytest.mark.parametrize("fail_on", ["DROP DATABASE", "INSERT INTO"])
def test_loading_stops_when_a_step_fails(tmp_path, fail_on):
    recorder = Recorder(fail_on=fail_on)

    with pytest.raises(review_data.ReviewDataError):
        review_data.load_review_database(services(tmp_path, recorder), DATASET_FILE, upgrade=lambda: 0)


def test_loading_stops_when_the_upgrade_fails(tmp_path):
    recorder = Recorder()

    with pytest.raises(review_data.ReviewDataError):
        review_data.load_review_database(services(tmp_path, recorder), DATASET_FILE, upgrade=lambda: 1)

    assert not any("INSERT INTO" in kwargs.get("input", b"").decode("utf-8") for _, kwargs in recorder.commands)


def test_a_dataset_that_is_not_json_is_reported(tmp_path):
    path = tmp_path / "broken.json"
    path.write_text("{ not json", encoding="utf-8")

    with pytest.raises(DatasetError):
        review_data.load_dataset(path)


def test_the_dataset_file_is_plain_utf8_json():
    assert json.loads(DATASET_FILE.read_text(encoding="utf-8"))["format-version"] == 1
