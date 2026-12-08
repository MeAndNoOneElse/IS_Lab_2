/*
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
*/
var showControllersOnly = false;
var seriesFilter = "";
var filtersOnlySampleSeries = true;

/*
 * Add header in statistics table to group metrics by category
 * format
 *
 */
function summaryTableHeader(header) {
    var newRow = header.insertRow(-1);
    newRow.className = "tablesorter-no-sort";
    var cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 1;
    cell.innerHTML = "Requests";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 3;
    cell.innerHTML = "Executions";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 7;
    cell.innerHTML = "Response Times (ms)";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 1;
    cell.innerHTML = "Throughput";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 2;
    cell.innerHTML = "Network (KB/sec)";
    newRow.appendChild(cell);
}

/*
 * Populates the table identified by id parameter with the specified data and
 * format
 *
 */
function createTable(table, info, formatter, defaultSorts, seriesIndex, headerCreator) {
    var tableRef = table[0];

    // Create header and populate it with data.titles array
    var header = tableRef.createTHead();

    // Call callback is available
    if(headerCreator) {
        headerCreator(header);
    }

    var newRow = header.insertRow(-1);
    for (var index = 0; index < info.titles.length; index++) {
        var cell = document.createElement('th');
        cell.innerHTML = info.titles[index];
        newRow.appendChild(cell);
    }

    var tBody;

    // Create overall body if defined
    if(info.overall){
        tBody = document.createElement('tbody');
        tBody.className = "tablesorter-no-sort";
        tableRef.appendChild(tBody);
        var newRow = tBody.insertRow(-1);
        var data = info.overall.data;
        for(var index=0;index < data.length; index++){
            var cell = newRow.insertCell(-1);
            cell.innerHTML = formatter ? formatter(index, data[index]): data[index];
        }
    }

    // Create regular body
    tBody = document.createElement('tbody');
    tableRef.appendChild(tBody);

    var regexp;
    if(seriesFilter) {
        regexp = new RegExp(seriesFilter, 'i');
    }
    // Populate body with data.items array
    for(var index=0; index < info.items.length; index++){
        var item = info.items[index];
        if((!regexp || filtersOnlySampleSeries && !info.supportsControllersDiscrimination || regexp.test(item.data[seriesIndex]))
                &&
                (!showControllersOnly || !info.supportsControllersDiscrimination || item.isController)){
            if(item.data.length > 0) {
                var newRow = tBody.insertRow(-1);
                for(var col=0; col < item.data.length; col++){
                    var cell = newRow.insertCell(-1);
                    cell.innerHTML = formatter ? formatter(col, item.data[col]) : item.data[col];
                }
            }
        }
    }

    // Add support of columns sort
    table.tablesorter({sortList : defaultSorts});
}

$(document).ready(function() {

    // Customize table sorter default options
    $.extend( $.tablesorter.defaults, {
        theme: 'blue',
        cssInfoBlock: "tablesorter-no-sort",
        widthFixed: true,
        widgets: ['zebra']
    });

    var data = {"OkPercent": 87.5, "KoPercent": 12.5};
    var dataset = [
        {
            "label" : "FAIL",
            "data" : data.KoPercent,
            "color" : "#FF6347"
        },
        {
            "label" : "PASS",
            "data" : data.OkPercent,
            "color" : "#9ACD32"
        }];
    $.plot($("#flot-requests-summary"), dataset, {
        series : {
            pie : {
                show : true,
                radius : 1,
                label : {
                    show : true,
                    radius : 3 / 4,
                    formatter : function(label, series) {
                        return '<div style="font-size:8pt;text-align:center;padding:2px;color:white;">'
                            + label
                            + '<br/>'
                            + Math.round10(series.percent, -2)
                            + '%</div>';
                    },
                    background : {
                        opacity : 0.5,
                        color : '#000'
                    }
                }
            }
        },
        legend : {
            show : true
        }
    });

    // Creates APDEX table
    createTable($("#apdexTable"), {"supportsControllersDiscrimination": true, "overall": {"data": [0.875, 500, 1500, "Total"], "isController": false}, "titles": ["Apdex", "T (Toleration threshold)", "F (Frustration threshold)", "Label"], "items": [{"data": [1.0, 500, 1500, "POST /bookcreatures/2/edit (обновить)"], "isController": false}, {"data": [1.0, 500, 1500, "05. Конфликт: параллельное обновление одного существа (id=17)"], "isController": true}, {"data": [1.0, 500, 1500, "03. Редактирование существа"], "isController": true}, {"data": [1.0, 500, 1500, "POST /bookcreatures/17/edit (параллельное обновление)"], "isController": false}, {"data": [1.0, 500, 1500, "POST /bookcreatures/new (создать)"], "isController": false}, {"data": [1.0, 500, 1500, "POST /bookcreatures/4/delete (удалить)"], "isController": false}, {"data": [0.0, 500, 1500, "08. Импорт существ из JSON"], "isController": true}, {"data": [0.0, 500, 1500, "GET /import (страница импорта)"], "isController": false}, {"data": [1.0, 500, 1500, "02. Создание существа"], "isController": true}, {"data": [1.0, 500, 1500, "01. Авторизация пользователя (JWT)"], "isController": true}, {"data": [1.0, 500, 1500, "07. Конфликт уникальности: параллельное создание с одинаковым именем"], "isController": true}, {"data": [1.0, 500, 1500, "POST /api/auth/login (получить JWT)"], "isController": false}, {"data": [1.0, 500, 1500, "POST /bookcreatures/10/delete (параллельное удаление)"], "isController": false}, {"data": [1.0, 500, 1500, "06. Конфликт: параллельное удаление одного существа (id=10)"], "isController": true}, {"data": [1.0, 500, 1500, "04. Удаление существа"], "isController": true}, {"data": [1.0, 500, 1500, "POST /bookcreatures/new (одинаковое имя conflictName)"], "isController": false}]}, function(index, item){
        switch(index){
            case 0:
                item = item.toFixed(3);
                break;
            case 1:
            case 2:
                item = formatDuration(item);
                break;
        }
        return item;
    }, [[0, 0]], 3);

    // Create statistics table
    createTable($("#statisticsTable"), {"supportsControllersDiscrimination": true, "overall": {"data": ["Total", 32, 4, 12.5, 7.906249999999997, 2, 28, 5.0, 28.0, 28.0, 28.0, 426.6666666666667, 169.16666666666669, 102.76041666666667], "isController": false}, "titles": ["Label", "#Samples", "FAIL", "Error %", "Average", "Min", "Max", "Median", "90th pct", "95th pct", "99th pct", "Transactions/s", "Received", "Sent"], "items": [{"data": ["POST /bookcreatures/2/edit (обновить)", 4, 0, 0.0, 5.5, 4, 8, 5.0, 8.0, 8.0, 8.0, 444.4444444444444, 176.2152777777778, 121.52777777777779], "isController": false}, {"data": ["05. Конфликт: параллельное обновление одного существа (id=17)", 4, 0, 0.0, 6.75, 3, 10, 7.0, 10.0, 10.0, 10.0, 307.69230769230774, 121.9951923076923, 85.33653846153847], "isController": true}, {"data": ["03. Редактирование существа", 4, 0, 0.0, 5.5, 4, 8, 5.0, 8.0, 8.0, 8.0, 444.4444444444444, 176.2152777777778, 121.52777777777779], "isController": true}, {"data": ["POST /bookcreatures/17/edit (параллельное обновление)", 4, 0, 0.0, 6.0, 3, 10, 5.5, 10.0, 10.0, 10.0, 307.69230769230774, 121.9951923076923, 85.33653846153847], "isController": false}, {"data": ["POST /bookcreatures/new (создать)", 4, 0, 0.0, 5.0, 4, 6, 5.0, 6.0, 6.0, 6.0, 666.6666666666666, 264.3229166666667, 233.72395833333331], "isController": false}, {"data": ["POST /bookcreatures/4/delete (удалить)", 4, 0, 0.0, 5.5, 4, 7, 5.5, 7.0, 7.0, 7.0, 333.3333333333333, 132.16145833333334, 67.05729166666667], "isController": false}, {"data": ["08. Импорт существ из JSON", 4, 4, 100.0, 3.25, 3, 4, 3.0, 4.0, 4.0, 4.0, 400.0, 158.59375, 47.65625], "isController": true}, {"data": ["GET /import (страница импорта)", 4, 4, 100.0, 3.0, 2, 4, 3.0, 4.0, 4.0, 4.0, 400.0, 158.59375, 47.65625], "isController": false}, {"data": ["02. Создание существа", 4, 0, 0.0, 5.0, 4, 6, 5.0, 6.0, 6.0, 6.0, 666.6666666666666, 264.3229166666667, 233.72395833333331], "isController": true}, {"data": ["01. Авторизация пользователя (JWT)", 4, 0, 0.0, 90.0, 90, 90, 90.0, 90.0, 90.0, 90.0, 44.44444444444444, 17.62152777777778, 8.940972222222223], "isController": true}, {"data": ["07. Конфликт уникальности: параллельное создание с одинаковым именем", 4, 0, 0.0, 5.5, 3, 8, 5.5, 8.0, 8.0, 8.0, 266.6666666666667, 105.72916666666667, 80.72916666666667], "isController": true}, {"data": ["POST /api/auth/login (получить JWT)", 4, 0, 0.0, 28.0, 28, 28, 28.0, 28.0, 28.0, 28.0, 142.85714285714286, 56.640625, 28.738839285714285], "isController": false}, {"data": ["POST /bookcreatures/10/delete (параллельное удаление)", 4, 0, 0.0, 4.75, 4, 6, 4.5, 6.0, 6.0, 6.0, 333.3333333333333, 132.16145833333334, 67.05729166666667], "isController": false}, {"data": ["06. Конфликт: параллельное удаление одного существа (id=10)", 4, 0, 0.0, 5.0, 4, 7, 4.5, 7.0, 7.0, 7.0, 333.3333333333333, 132.16145833333334, 67.05729166666667], "isController": true}, {"data": ["04. Удаление существа", 4, 0, 0.0, 5.75, 4, 8, 5.5, 8.0, 8.0, 8.0, 333.3333333333333, 132.16145833333334, 67.05729166666667], "isController": true}, {"data": ["POST /bookcreatures/new (одинаковое имя conflictName)", 4, 0, 0.0, 5.5, 3, 8, 5.5, 8.0, 8.0, 8.0, 266.6666666666667, 105.72916666666667, 80.72916666666667], "isController": false}]}, function(index, item){
        switch(index){
            // Errors pct
            case 3:
                item = item.toFixed(2) + '%';
                break;
            // Mean
            case 4:
            // Mean
            case 7:
            // Median
            case 8:
            // Percentile 1
            case 9:
            // Percentile 2
            case 10:
            // Percentile 3
            case 11:
            // Throughput
            case 12:
            // Kbytes/s
            case 13:
            // Sent Kbytes/s
                item = item.toFixed(2);
                break;
        }
        return item;
    }, [[0, 0]], 0, summaryTableHeader);

    // Create error table
    createTable($("#errorsTable"), {"supportsControllersDiscrimination": false, "titles": ["Type of error", "Number of errors", "% in errors", "% in all samples"], "items": [{"data": ["Страница импорта доступна", 4, 100.0, 12.5], "isController": false}]}, function(index, item){
        switch(index){
            case 2:
            case 3:
                item = item.toFixed(2) + '%';
                break;
        }
        return item;
    }, [[1, 1]]);

        // Create top5 errors by sampler
    createTable($("#top5ErrorsBySamplerTable"), {"supportsControllersDiscrimination": false, "overall": {"data": ["Total", 32, 4, "Страница импорта доступна", 4, "", "", "", "", "", "", "", ""], "isController": false}, "titles": ["Sample", "#Samples", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors"], "items": [{"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": ["GET /import (страница импорта)", 4, 4, "Страница импорта доступна", 4, "", "", "", "", "", "", "", ""], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}]}, function(index, item){
        return item;
    }, [[0, 0]], 0);

});
