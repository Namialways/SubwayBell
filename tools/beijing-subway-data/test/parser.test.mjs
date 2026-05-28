import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";
import test from "node:test";
import assert from "node:assert/strict";
import { parseBjmoaFirstLast } from "../src/sources/bjmoa.js";
import { parseBjsubwayDistances, parseBjsubwayFirstLast } from "../src/sources/bjsubway.js";
import { parseMtrLinePage } from "../src/sources/mtr.js";
import { deriveSegments } from "../src/derive-segments.js";
import { normalizeTrainTime, parseTrainTimeToMinutes } from "../src/time.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const fixtureDir = path.join(__dirname, "fixtures");

test("normalizes valid train times and rejects out-of-range values", () => {
  assert.equal(normalizeTrainTime("5:09"), "05:09");
  assert.equal(normalizeTrainTime("次日1:02"), "次日01:02");
  assert.equal(parseTrainTimeToMinutes("次日01:02"), 1502);
  assert.equal(normalizeTrainTime("25:99"), null);
});

test("parses Beijing Subway first/last train and distance tables", async () => {
  const firstLast = await readFixture("bjsubway-smcsj.html");
  const distances = await readFixture("bjsubway-zjgls.html");

  const records = parseBjsubwayFirstLast(firstLast);
  const distanceRecords = parseBjsubwayDistances(distances);

  assert.deepEqual(records.get("测试线").stations, ["起点", "中间", "终点"]);
  assert.equal(records.get("测试线").windows[0].firstTrain, "05:00");
  assert.equal(distanceRecords.get("测试线")[0].distanceMeters, 1000);
});

test("skips spaced Beijing Subway multirow headers", () => {
  const records = parseBjsubwayFirstLast(`
    <table>
      <tr><td colspan="8">10号线首末车时刻表</td></tr>
      <tr>
        <td>车站 名称</td>
        <td colspan="4">下行（内环） 巴沟-国贸-宋家庄-车道沟方向</td>
        <td colspan="3">上行（外环） 车道沟-宋家庄-国贸-巴沟方向</td>
      </tr>
      <tr>
        <td>首车 时间</td><td colspan="3">末车时间</td>
        <td>首车 时间</td><td colspan="2">末车时间</td>
      </tr>
      <tr>
        <td>全程</td><td>终点站巴沟</td><td>终点站 成寿寺</td>
        <td>全程</td><td>终点站 车道沟</td>
      </tr>
      <tr><td>巴沟</td><td>4:37</td><td>22:31</td><td>--</td><td>22:55</td><td>4:49</td><td>22:34</td><td>0:19</td></tr>
      <tr><td>苏州街</td><td>4:39</td><td>20:49</td><td>22:33</td><td>22:57</td><td>6:19</td><td>22:32</td><td>0:17</td></tr>
    </table>
  `);

  assert.deepEqual(records.get("10号线").stations, ["巴沟", "苏州街"]);
});

test("skips Beijing Subway direction-only header rows", () => {
  const records = parseBjsubwayFirstLast(`
    <table>
      <tr><td colspan="7">13号线首末车时刻表</td></tr>
      <tr>
        <td>车站 名称</td><td colspan="2">首车时间</td>
        <td colspan="2">全程 末班车时间</td><td colspan="2">半程 末班车时间</td>
      </tr>
      <tr>
        <td>往西直门</td><td>往东直门</td><td>往西直门</td>
        <td>往东直门</td><td>往霍营站</td><td>往回龙观站</td>
      </tr>
      <tr><td>西直门</td><td>--</td><td>5:34</td><td>--</td><td>22:41</td><td>23:54</td><td>--</td></tr>
      <tr><td>大钟寺</td><td>5:26</td><td>5:38</td><td>23:43</td><td>22:45</td><td>23:58</td><td>--</td></tr>
    </table>
  `);

  assert.deepEqual(records.get("13号线").stations, ["西直门", "大钟寺"]);
});

test("parses MTR Nuxt timetable content", async () => {
  const parsed = parseMtrLinePage(await readFixture("mtr-line-4.html"));

  assert.equal(parsed.lineName, "测试MTR线");
  assert.deepEqual(parsed.stations, ["A站", "B站"]);
  assert.equal(parsed.windows.find((window) => window.direction === "backward").stationName, "B站");
});

test("parses BJMOA first/last train tables", async () => {
  const parsed = parseBjmoaFirstLast(await readFixture("bjmoa-station-list.html"));

  assert.equal(parsed.lineName, "燕房线");
  assert.deepEqual(parsed.stations, ["甲站", "乙站"]);
  assert.equal(parsed.windows.length, 4);
});

test("derives adjacent segments from train time deltas before distance fallback", () => {
  const stationIdsByName = new Map([
    ["A", "a"],
    ["B", "b"],
    ["C", "c"],
  ]);
  const result = deriveSegments({
    lineId: "line-test",
    profileId: "weekday",
    direction: "forward",
    stations: ["A", "B", "C"],
    stationIdsByName,
    windows: [
      { stationName: "A", direction: "forward", firstTrain: "05:00", lastTrain: "23:00" },
      { stationName: "B", direction: "forward", firstTrain: "05:02", lastTrain: "23:02" },
      { stationName: "C", direction: "forward", firstTrain: null, lastTrain: null },
    ],
    distances: [{ fromStationName: "B", toStationName: "C", distanceMeters: 1000 }],
    speedType: "normal",
  });

  assert.equal(result.segments[0].durationSeconds, 120);
  assert.equal(result.segments[0].sourceType, "timeDelta");
  assert.equal(result.segments[1].sourceType, "distanceEstimate");
  assert.equal(result.report[0].sourceType, "timeDelta");
  assert.equal(result.report[1].sourceType, "distanceEstimate");
});

async function readFixture(fileName) {
  return fs.readFile(path.join(fixtureDir, fileName), "utf8");
}
