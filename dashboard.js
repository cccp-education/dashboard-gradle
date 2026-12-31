(function () {
  "use strict";

  function normalize(value) {
    return (value || "")
      .toString()
      .toLowerCase()
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "");
  }

  function setupBoroughFilter() {
    var input = document.querySelector('[data-dashboard-filter="borough"]');
    if (!input) {
      return;
    }
    var rows = Array.prototype.slice.call(document.querySelectorAll("[data-borough-name]"));
    var empty = document.getElementById("borough-filter-empty");
    var apply = function () {
      var query = normalize(input.value);
      var visible = 0;
      rows.forEach(function (row) {
        var haystack = normalize(
          [
            row.getAttribute("data-borough-name"),
            row.getAttribute("data-borough-project"),
            row.textContent,
          ].join(" ")
        );
        var match = !query || haystack.indexOf(query) !== -1;
        row.hidden = !match;
        if (match) {
          visible += 1;
        }
      });
      if (empty) {
        empty.hidden = visible !== 0;
      }
    };
    input.addEventListener("input", apply);
    apply();
  }

  function setupEpicFilter() {
    var input = document.querySelector('[data-dashboard-filter="epics"]');
    if (!input) {
      return;
    }
    var status = document.getElementById("epic-status-filter");
    var rows = Array.prototype.slice.call(document.querySelectorAll("tr[data-status]"));
    var empty = document.getElementById("epic-filter-empty");
    var count = document.getElementById("epic-filter-count");
    var apply = function () {
      var query = normalize(input.value);
      var wanted = status ? status.value : "";
      var visible = 0;
      rows.forEach(function (row) {
        var textMatch = !query || normalize(row.textContent).indexOf(query) !== -1;
        var statusMatch = !wanted || row.getAttribute("data-status") === wanted;
        var match = textMatch && statusMatch;
        row.hidden = !match;
        if (match) {
          visible += 1;
        }
      });
      if (empty) {
        empty.hidden = visible !== 0 || rows.length === 0;
      }
      if (count) {
        count.textContent = visible + " / " + rows.length;
      }
    };
    input.addEventListener("input", apply);
    if (status) {
      status.addEventListener("change", apply);
    }
    apply();
  }

  function init() {
    setupBoroughFilter();
    setupEpicFilter();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
