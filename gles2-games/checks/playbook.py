"""Optional single-player workbook. Only entered sessions can earn play credit."""

from openpyxl import Workbook, load_workbook
from openpyxl.formatting.rule import CellIsRule
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.utils import get_column_letter as L
from openpyxl.worksheet.datavalidation import DataValidation

LONG = {17, 19, 25, 28, 31, 33, 41, 42, 43}


def workbook(path, rows, revision, prompts):
    count = len(rows)
    end = 4 + count
    book = Workbook()
    book.remove(book.active)

    def fill(color):
        return PatternFill("solid", fgColor=color)

    def page(title, subtitle, cols, widths, count, height, freeze="C5"):
        s = book.create_sheet(title)
        s.sheet_view.showGridLines = False
        s.sheet_view.zoomScale = 90
        s.sheet_properties.pageSetUpPr.fitToPage = True
        s.page_setup.orientation = "landscape"
        s.page_setup.fitToWidth = 1
        s.page_setup.fitToHeight = 0
        s.print_title_rows = "1:4"
        s.sheet_properties.tabColor = "16847C"
        for row, content in enumerate(
            ["S III    /    " + title.upper() + "     •     " + revision, subtitle], 1
        ):
            s.merge_cells(
                start_row=row, start_column=1, end_row=row, end_column=len(cols)
            )
            c = s.cell(row, 1, content)
            c.fill = fill("12344A" if row == 1 else "D5EFEA")
            c.font = Font(
                name="Calibri",
                size=15 if row == 1 else 11,
                bold=True,
                color="FFFFFF" if row == 1 else "11384A",
            )
            c.alignment = Alignment(vertical="center", indent=1)
            s.row_dimensions[row].height = 31 if row == 1 else 25
        s.row_dimensions[3].height = 5
        s.row_dimensions[4].height = 33
        for j, (col, width) in enumerate(zip(cols, widths), 1):
            s.column_dimensions[L(j)].width = width
            c = s.cell(4, j, col)
            c.fill = fill("136962")
            c.font = Font(name="Calibri", bold=True, color="FFFFFF")
            c.alignment = Alignment(
                horizontal="left", vertical="center", wrap_text=True, indent=1
            )
        for i in range(5, count + 5):
            s.row_dimensions[i].height = height
            for j in range(1, len(cols) + 1):
                c = s.cell(i, j)
                c.fill = fill("E2F1F0" if j == 1 else "F1F6F9" if i % 2 else "FAFCFD")
                c.font = Font(
                    name="Calibri",
                    color="14394A",
                    bold=j == 1 or j == 2 and title != "Issues",
                )
                c.alignment = Alignment(
                    wrap_text=True, vertical="center", horizontal="left", indent=1
                )
        s.auto_filter.ref = f"A4:{L(len(cols))}{count + 4}"
        s.freeze_panes = freeze
        return s

    def choices(s, r, opts):
        v = DataValidation(
            type="list",
            formula1='"' + opts + '"',
            allow_blank=True,
            showErrorMessage=True,
        )
        v.error = "Select a value from the list."
        s.add_data_validation(v)
        v.add(r)
        for txt, color in [
            ("Blocked", "FFD9CE"),
            ("Blocker", "FFD9CE"),
            ("Passed", "C4EED6"),
            ("Issue", "FFE6AA"),
            ("Retest", "FFE6AA"),
        ]:
            if txt in opts.split(","):
                s.conditional_formatting.add(
                    r,
                    CellIsRule(
                        operator="equal", formula=['"' + txt + '"'], fill=fill(color)
                    ),
                )

    def numbers(sheet, cells, low, high):
        v = DataValidation(
            type="whole",
            operator="between",
            formula1=str(low),
            formula2=str(high),
            allow_blank=True,
            showErrorMessage=True,
        )
        v.error = f"Use a whole number from {low} to {high}."
        sheet.add_data_validation(v)
        v.add(cells)

    dashboard = page(
        "Coverage",
        "Only the Lead and Decision notes columns are for editing. Longer sessions and first plays are separate.",
        [
            "ID",
            "Game",
            "Phone checks",
            "First play",
            "Deep goal (min)",
            "Deep visits",
            "Resume OK",
            "Total min",
            "Enjoyment",
            "Clarity",
            "Controls",
            "Difficulty",
            "Play again",
            "Open major+",
            "All open",
            "Lead",
            "Decision notes",
            "Playtest",
        ],
        [7, 32, 23, 12, 12, 11, 12, 11, 13, 11, 11, 13, 11, 12, 10, 16, 40, 20],
        count,
        43,
    )
    sessions = page(
        "Sessions",
        "One row per visit. Use a consistent tester alias. Scores run from 1 to 5. High difficulty means harder.",
        [
            "Game ID",
            "Tester alias",
            "Day",
            "Type",
            "Minutes",
            "Inherited save / level",
            "First goal in your words",
            "First confusion",
            "Highest point reached",
            "Resume",
            "Enjoyment",
            "Clarity",
            "Controls",
            "Difficulty",
            "Play again",
            "Best moment",
            "Reason for stopping",
            "One change",
            "Issue IDs",
            "First credit",
            "Deep credit",
        ],
        [
            10,
            17,
            8,
            14,
            10,
            28,
            36,
            36,
            26,
            14,
            12,
            10,
            12,
            12,
            12,
            36,
            28,
            34,
            16,
            10,
            10,
        ],
        400,
        54,
    )
    issues = page(
        "Issues",
        "Use the number from Coverage. An issue stays open until the fix passes a retest.",
        [
            "Issue ID",
            "Game ID",
            "Severity",
            "State",
            "Tester",
            "Device / OS",
            "Build",
            "Day / time",
            "Level / saved state",
            "Steps from launch",
            "Expected",
            "Observed",
            "Frequency",
            "Evidence",
            "Retest build",
            "Retested by",
            "Result",
        ],
        [12, 10, 15, 14, 17, 21, 16, 17, 22, 45, 34, 42, 15, 29, 16, 16, 35],
        250,
        46,
    )
    challenges = page(
        "Challenges",
        "Read only after an unaided first play. Use Sessions for observations.",
        [
            "ID",
            "Game",
            "Play challenge",
            "Target minutes",
            "Player 1",
            "Player 2",
            "Long visit by",
        ],
        [8, 30, 80, 13, 18, 18, 18],
        count,
        55,
    )
    choices(dashboard, f"P5:P{end}", "Pending,Hold,Approved")
    choices(sessions, "D5:D404", "First,Deep,Return,Retest")
    choices(sessions, "J5:J404", "Passed,Issue,Blocked,Untested")
    numbers(sessions, "A5:A404", 1, count)
    numbers(sessions, "C5:C404", 1, 14)
    numbers(sessions, "E5:E404", 1, 1440)
    numbers(sessions, "K5:O404", 1, 5)
    choices(issues, "C5:C254", "Blocker,Major,Minor,Polish")
    choices(issues, "D5:D254", "Open,Confirmed,Fixed,Retest,Closed")
    numbers(issues, "B5:B254", 1, count)
    for i in range(5, 405):
        # Count a given alias only once per game even if the pair appears repeatedly.
        sessions.cell(
            i,
            20,
            f'=IF(AND(A{i}<>"",B{i}<>"",D{i}="First",E{i}>=5,COUNTIFS(A$5:A{i},A{i},B$5:B{i},B{i},D$5:D{i},"First",E$5:E{i},">=5")=1),1,0)',
        )
        sessions.cell(
            i,
            21,
            f'=IFERROR(IF(AND(A{i}<>"",B{i}<>"",D{i}="Deep",E{i}>=VLOOKUP(A{i},Coverage!$A$5:$E${end},5,FALSE)),1,0),0)',
        )
    for col in "TU":
        sessions.column_dimensions[col].hidden = True
    handset = page(
        "Phone",
        "Automated tests on the S III. Read after the first play. Review flags need a note from the lead.",
        ["ID", "Game", "Phone checks", "Restore and test notes"],
        [8, 32, 19, 99],
        count,
        43,
    )
    for i, (row, prompt) in enumerate(zip(rows, prompts), 5):
        game = i - 4
        minutes = 30 if game in LONG else 15
        for s in dashboard, challenges, handset:
            s.cell(i, 1, game).number_format = "00"
            s.cell(i, 2, row["title"])
        challenges.cell(i, 3, prompt)
        challenges.cell(i, 4, minutes)
        handset.cell(i, 3, row["status"])
        handset.cell(i, 4, row["observation"])
        dashboard.cell(i, 3, row["status"])
        dashboard.cell(i, 5, minutes)
        dashboard.cell(i, 16, "Pending")
        for j, k in [(4, "T"), (6, "U"), (8, "E")]:
            dashboard.cell(
                i, j, f"=SUMIF(Sessions!A$5:A$404,A{i},Sessions!{k}$5:{k}$404)"
            )
        dashboard.cell(
            i, 7, f'=COUNTIFS(Sessions!A$5:A$404,A{i},Sessions!J$5:J$404,"Passed")'
        )
        for j, k in enumerate("KLMNO", 9):
            dashboard.cell(
                i,
                j,
                f'=IFERROR(ROUND(AVERAGEIF(Sessions!A$5:A$404,A{i},Sessions!{k}$5:{k}$404),1),"")',
            )
        cond = f'Issues!B$5:B$254,A{i},Issues!D$5:D$254,"<>Closed"'
        dashboard.cell(
            i,
            14,
            "="
            + "+".join(
                f'COUNTIFS({cond},Issues!C$5:C$254,"{sev}")'
                for sev in ["Major", "Blocker"]
            ),
        )
        dashboard.cell(i, 15, f"=COUNTIFS({cond})")
        dashboard.cell(
            i,
            18,
            f'=IF(OR(N{i}>0,P{i}="Hold",C{i}="Blocked"),"Hold",IF(OR(D{i}<1,F{i}<1,G{i}<1,COUNT(I{i}:M{i})<5),"Needs play",IF(OR(O{i}>0,P{i}<>"Approved",AND(OR(C{i}<>"Passed",MIN(I{i}:K{i},M{i})<3),Q{i}="")),"Review","Ready")))',
        )
    for value, color in [
        ("Hold", "FFC6AD"),
        ("Review", "FFE6AA"),
        ("Needs play", "FFE6AA"),
        ("Ready", "BAEBCB"),
    ]:
        dashboard.conditional_formatting.add(
            f"R5:R{end}",
            CellIsRule(operator="equal", formula=['"' + value + '"'], fill=fill(color)),
        )
    book.save(path)
    loaded = load_workbook(path)
    assert (
        loaded["Coverage"][f"A{end}"].value == count
        and loaded["Challenges"][f"C{end}"].value == prompts[-1]
    )
    assert (
        loaded["Coverage"][f"R{end}"].data_type == "f"
        and loaded["Sessions"]["U404"].data_type == "f"
    )
    assert len(loaded["Sessions"].data_validations.dataValidation) == 6
