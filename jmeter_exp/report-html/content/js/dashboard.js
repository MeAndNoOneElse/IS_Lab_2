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

    var data = {"OkPercent": 38.23529411764706, "KoPercent": 61.76470588235294};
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
    createTable($("#apdexTable"), {"supportsControllersDiscrimination": true, "overall": {"data": [0.3560606060606061, 500, 1500, "Total"], "isController": false}, "titles": ["Apdex", "T (Toleration threshold)", "F (Frustration threshold)", "Label"], "items": [{"data": [0.25, 500, 1500, "02 POST /bookcreatures/new (создать)"], "isController": false}, {"data": [0.25, 500, 1500, "03 POST /bookcreatures/2/edit (обновить)"], "isController": false}, {"data": [0.25, 500, 1500, "07 POST /bookcreatures/new (одинаковое имя conflictName)"], "isController": false}, {"data": [0.25, 500, 1500, "05. Конфликт: параллельное обновление одного существа (id=17)"], "isController": true}, {"data": [1.0, 500, 1500, "99. Teardown: возврат БД в исходное состояние — SQL"], "isController": false}, {"data": [0.25, 500, 1500, "03. Редактирование существа"], "isController": true}, {"data": [0.25, 500, 1500, "08. Импорт существ из JSON"], "isController": true}, {"data": [0.25, 500, 1500, "02. Создание существа"], "isController": true}, {"data": [1.0, 500, 1500, "01. Авторизация пользователя (JWT)"], "isController": true}, {"data": [0.25, 500, 1500, "05 POST /bookcreatures/17/edit (параллельное обновление)"], "isController": false}, {"data": [0.25, 500, 1500, "07. Конфликт уникальности: параллельное создание с одинаковым именем"], "isController": true}, {"data": [0.25, 500, 1500, "06 POST /bookcreatures/10/delete (параллельное удаление)"], "isController": false}, {"data": [0.25, 500, 1500, "06. Конфликт: параллельное удаление одного существа (id=10)"], "isController": true}, {"data": [1.0, 500, 1500, "01 POST /api/auth/login (получить JWT)"], "isController": false}, {"data": [0.25, 500, 1500, "08 POST /import (загрузка import_jmeter.json)"], "isController": false}, {"data": [0.25, 500, 1500, "04. Удаление существа"], "isController": true}, {"data": [0.5, 500, 1500, "00a. Setup: сброс БД в исходное состояние — SQL"], "isController": false}, {"data": [0.25, 500, 1500, "04 POST /bookcreatures/4/delete (удалить)"], "isController": false}]}, function(index, item){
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
    createTable($("#statisticsTable"), {"supportsControllersDiscrimination": true, "overall": {"data": ["Total", 34, 21, 61.76470588235294, 135.49999999999994, 33, 814, 89.0, 343.0, 460.75, 814.0, 16.04530438886267, 7.009681748466257, 7.550270617036337], "isController": false}, "titles": ["Label", "#Samples", "FAIL", "Error %", "Average", "Min", "Max", "Median", "90th pct", "95th pct", "99th pct", "Transactions/s", "Received", "Sent"], "items": [{"data": ["02 POST /bookcreatures/new (создать)", 4, 3, 75.0, 130.5, 118, 149, 127.5, 149.0, 149.0, 149.0, 26.845637583892618, 12.354498741610739, 13.71119966442953], "isController": false}, {"data": ["03 POST /bookcreatures/2/edit (обновить)", 4, 3, 75.0, 85.5, 65, 110, 83.5, 110.0, 110.0, 110.0, 36.36363636363636, 18.306107954545453, 17.897727272727273], "isController": false}, {"data": ["07 POST /bookcreatures/new (одинаковое имя conflictName)", 4, 3, 75.0, 81.0, 50, 114, 80.0, 114.0, 114.0, 114.0, 35.08771929824561, 15.607867324561402, 17.886513157894736], "isController": false}, {"data": ["05. Конфликт: параллельное обновление одного существа (id=17)", 4, 3, 75.0, 105.5, 57, 153, 106.0, 153.0, 153.0, 153.0, 26.143790849673202, 13.180402369281046, 12.9953022875817], "isController": true}, {"data": ["99. Teardown: возврат БД в исходное состояние — SQL", 1, 0, 0.0, 40.0, 40, 40, 40.0, 40.0, 40.0, 40.0, 25.0, 0.0, 0.0], "isController": false}, {"data": ["03. Редактирование существа", 4, 3, 75.0, 103.25, 65, 140, 104.0, 140.0, 140.0, 140.0, 28.57142857142857, 14.383370535714285, 14.062499999999998], "isController": true}, {"data": ["08. Импорт существ из JSON", 4, 3, 75.0, 95.0, 57, 141, 91.0, 141.0, 141.0, 141.0, 19.51219512195122, 8.188833841463415, 18.306974085365855], "isController": true}, {"data": ["02. Создание существа", 4, 3, 75.0, 130.75, 119, 149, 127.5, 149.0, 149.0, 149.0, 26.666666666666668, 12.272135416666668, 13.619791666666668], "isController": true}, {"data": ["01. Авторизация пользователя (JWT)", 4, 0, 0.0, 393.75, 391, 396, 394.0, 396.0, 396.0, 396.0, 10.101010101010102, 5.533854166666666, 2.2490530303030303], "isController": true}, {"data": ["05 POST /bookcreatures/17/edit (параллельное обновление)", 4, 3, 75.0, 80.25, 57, 107, 78.5, 107.0, 107.0, 107.0, 37.38317757009346, 18.846743574766357, 18.582067757009344], "isController": false}, {"data": ["07. Конфликт уникальности: параллельное создание с одинаковым именем", 4, 3, 75.0, 107.5, 68, 162, 100.0, 162.0, 162.0, 162.0, 24.691358024691358, 10.983314043209877, 12.586805555555555], "isController": true}, {"data": ["06 POST /bookcreatures/10/delete (параллельное удаление)", 4, 3, 75.0, 80.75, 60, 107, 78.0, 107.0, 107.0, 107.0, 37.38317757009346, 15.588492990654206, 15.515478971962617], "isController": false}, {"data": ["06. Конфликт: параллельное удаление одного существа (id=10)", 4, 3, 75.0, 107.75, 90, 136, 102.5, 136.0, 136.0, 136.0, 25.477707006369428, 10.624004777070065, 10.574243630573248], "isController": true}, {"data": ["01 POST /api/auth/login (получить JWT)", 4, 0, 0.0, 343.0, 343, 343, 343.0, 343.0, 343.0, 343.0, 11.661807580174926, 6.388939504373178, 2.5965743440233235], "isController": false}, {"data": ["08 POST /import (загрузка import_jmeter.json)", 4, 3, 75.0, 60.0, 33, 139, 34.0, 139.0, 139.0, 139.0, 28.77697841726619, 12.077057104316546, 26.999494154676256], "isController": false}, {"data": ["04. Удаление существа", 4, 3, 75.0, 102.5, 57, 148, 102.5, 148.0, 148.0, 148.0, 27.027027027027028, 11.25026393581081, 11.190878378378379], "isController": true}, {"data": ["00a. Setup: сброс БД в исходное состояние — SQL", 1, 0, 0.0, 814.0, 814, 814, 814.0, 814.0, 814.0, 814.0, 1.2285012285012284, 0.0, 0.0], "isController": false}, {"data": ["04 POST /bookcreatures/4/delete (удалить)", 4, 3, 75.0, 77.25, 57, 102, 75.0, 102.0, 102.0, 102.0, 39.21568627450981, 16.32391237745098, 16.237745098039216], "isController": false}]}, function(index, item){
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
    createTable($("#errorsTable"), {"supportsControllersDiscrimination": false, "titles": ["Type of error", "Number of errors", "% in errors", "% in all samples"], "items": [{"data": ["404", 6, 28.571428571428573, 17.647058823529413], "isController": false}, {"data": ["409", 15, 71.42857142857143, 44.11764705882353], "isController": false}]}, function(index, item){
        switch(index){
            case 2:
            case 3:
                item = item.toFixed(2) + '%';
                break;
        }
        return item;
    }, [[1, 1]]);

        // Create top5 errors by sampler
    createTable($("#top5ErrorsBySamplerTable"), {"supportsControllersDiscrimination": false, "overall": {"data": ["Total", 34, 21, "409", 15, "404", 6, "", "", "", "", "", ""], "isController": false}, "titles": ["Sample", "#Samples", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors"], "items": [{"data": ["02 POST /bookcreatures/new (создать)", 4, 3, "409", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": ["03 POST /bookcreatures/2/edit (обновить)", 4, 3, "409", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": ["07 POST /bookcreatures/new (одинаковое имя conflictName)", 4, 3, "409", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": ["05 POST /bookcreatures/17/edit (параллельное обновление)", 4, 3, "409", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": [], "isController": false}, {"data": ["06 POST /bookcreatures/10/delete (параллельное удаление)", 4, 3, "404", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": ["08 POST /import (загрузка import_jmeter.json)", 4, 3, "409", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": ["04 POST /bookcreatures/4/delete (удалить)", 4, 3, "404", 3, "", "", "", "", "", "", "", ""], "isController": false}]}, function(index, item){
        return item;
    }, [[0, 0]], 0);

});
