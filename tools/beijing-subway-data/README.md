# 北京地铁默认数据生成器

这个工具只在开发阶段运行，用官方网页生成应用内置的 `default_subway_archive.json`。Android 应用运行时不抓取网页。

常用命令：

```bash
node --test tools/beijing-subway-data/test/*.test.mjs
node tools/beijing-subway-data/src/generate-default-archive.mjs
```

输出文件：

- `app/src/main/assets/default_subway_archive.json`
- `tools/beijing-subway-data/build/source-manifest.json`
- `tools/beijing-subway-data/build/report.md`

如果官方页面临时无法访问，工具会优先使用 `build/snapshots/` 中最近一次成功抓取的快照，并在报告里标记。
