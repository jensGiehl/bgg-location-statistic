const titleOrder = new Intl.Collator(document.documentElement.lang, { numeric: true, sensitivity: "base" });

for (const table of document.querySelectorAll("table[data-sortable]")) {
    const body = table.tBodies[0];
    const originalRows = Array.from(body.rows);
    let activeHeader = table.tHead.querySelector("[aria-sort]");

    for (const header of table.tHead.rows[0].cells) {
        const button = document.createElement("button");
        button.type = "button";
        const indicator = document.createElement("span");
        indicator.className = "sort-indicator";
        indicator.setAttribute("aria-hidden", "true");
        button.append(...header.childNodes, indicator);
        header.append(button);

        const isNumeric = header.dataset.sortType === "number";
        button.addEventListener("click", () => {
            const descending = header.getAttribute("aria-sort") === "ascending";
            const direction = descending ? -1 : 1;
            const entries = originalRows.map(row => {
                const cell = row.cells[header.cellIndex];
                const rawValue = cell.dataset.sortValue;
                const value = isNumeric ? (rawValue ? Number(rawValue) : null) : cell.textContent.trim();
                return { row, value };
            });

            entries.sort((first, second) => {
                if (first.value === null) return second.value === null ? 0 : 1;
                if (second.value === null) return -1;
                const order = isNumeric ? first.value - second.value : titleOrder.compare(first.value, second.value);
                return order * direction;
            });

            const sortedRows = document.createDocumentFragment();
            for (const { row } of entries) sortedRows.append(row);
            body.append(sortedRows);
            activeHeader?.removeAttribute("aria-sort");
            header.setAttribute("aria-sort", descending ? "descending" : "ascending");
            activeHeader = header;
        });
    }

    table.classList.add("is-sortable");
}
