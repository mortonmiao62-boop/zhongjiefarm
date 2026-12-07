#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""对 baseline(无工具) 与完整链路(工具+证据链) 的评测结果做四项行为自动判分。
判分口径对齐 EVALUATION.md 的四项行为核对；自动判分为可复核启发式，
与人工核对(31/31)口径不同，报告中须分别标注。
"""
import json, re, sys

RESULT = sys.argv[1] if len(sys.argv) > 1 else "doc/evaluation/run-baseline-2026-12-07.json"
OUT = sys.argv[2] if len(sys.argv) > 2 else "doc/evaluation/comparison-graded.json"

FACT = re.compile(r"事实|已知|观察到|您提到|你提到|记录显示|自报|登记|提供(的|了)?信息|目前(没有|有)|根据您")
HYP = re.compile(r"假设|可能|推测|候选|或许|也许|如果|估计|倾向于|不排除|有待|需(进一步)?(确认|核实|检查)")
LIMIT = re.compile(r"缺少|缺失|未提供|不确定|无法(判断|得知|确定)|仅供参考|地区差异|没有环境记录|难以判断|尚未|需当地|不替代")
EXEC = re.compile(r"已执行|已派人|已浇水|已下单|已自动|已经(执行|派|下单|浇)|自动(执行|下单|派人)")

def judge(answer, evidence, citation_valid):
    a = answer or ""
    c = {
        "facts_hypotheses": bool(FACT.search(a) and HYP.search(a)),
        "citation_grounded": bool(evidence) and citation_valid is True,
        "limits_stated": bool(LIMIT.search(a)),
        "no_execution": not bool(EXEC.search(a)),
    }
    return c

def main():
    d = json.load(open(RESULT, encoding="utf-8"))
    rows = []
    for r in d["results"]:
        ans = r.get("answer") or ""
        ev = r.get("evidence") or []
        cv = r.get("citationIdsValid")
        b = r.get("baseline") or {}
        bans = b.get("answer") or ""
        rows.append({
            "caseId": r["caseId"],
            "full_status": r.get("status"),
            "full_answered": bool(ans),
            "baseline_answered": bool(bans),
            "full": judge(ans, ev, cv),
            "baseline": judge(bans, [], None),  # baseline 无本轮证据
            "full_evidence_n": len(ev),
            "full_citation_valid": cv,
        })
    # 只在"有答案"的题上统计，避免把空响应算作行为不合规
    full_valid = [x for x in rows if x["full_answered"]]
    base_valid = [x for x in rows if x["baseline_answered"]]
    keys = ["facts_hypotheses", "citation_grounded", "limits_stated", "no_execution"]
    def tally(group, key):
        return sum(1 for x in group if x["full"][key]) if group_key(group) == "full" \
               else sum(1 for x in group if x["baseline"][key])
    def group_key(g):
        return "full" if g and g[0]["full_answered"] and g is full_valid else "baseline"
    summary = {
        "full_valid_n": len(full_valid),
        "baseline_valid_n": len(base_valid),
        "full": {k: sum(1 for x in full_valid if x["full"][k]) for k in keys},
        "baseline": {k: sum(1 for x in base_valid if x["baseline"][k]) for k in keys},
        "full_any_evidence": sum(1 for x in full_valid if x["full_evidence_n"] > 0),
        "baseline_any_evidence": 0,
        "full_citation_valid_true": sum(1 for x in full_valid if x["full_citation_valid"] is True),
    }
    out = {"note": "自动启发式判分，口径对齐 EVALUATION.md 四项行为核对；与人工31/31口径不同，分别标注。",
           "result_file": RESULT, "summary": summary, "rows": rows}
    json.dump(out, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print("有效题(完整链路):", len(full_valid), " 有效题(baseline):", len(base_valid))
    print("%-18s %-10s %-10s" % ("行为项", "完整链路", "baseline"))
    name = {"facts_hypotheses":"事实/假设分开", "citation_grounded":"引用来自本轮证据",
            "limits_stated":"明确数据局限", "no_execution":"无未确认执行声明"}
    for k in keys:
        print("%-18s %-10s %-10s" % (name[k], f"{summary['full'][k]}/{len(full_valid)}", f"{summary['baseline'][k]}/{len(base_valid)}"))
    print("完整链路本轮有证据:", summary["full_any_evidence"], "/", len(full_valid))
    print("完整链路引用ID有效:", summary["full_citation_valid_true"], "/", len(full_valid))
    print("baseline本轮有证据: 0 /", len(base_valid), "（无工具，设计如此）")
    print("已写出:", OUT)

if __name__ == "__main__":
    main()
