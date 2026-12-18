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

    var data = {"OkPercent": 76.3157894736842, "KoPercent": 23.68421052631579};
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
    createTable($("#apdexTable"), {"supportsControllersDiscrimination": true, "overall": {"data": [0.7, 500, 1500, "Total"], "isController": false}, "titles": ["Apdex", "T (Toleration threshold)", "F (Frustration threshold)", "Label"], "items": [{"data": [1.0, 500, 1500, "POST /bookcreatures/2/edit (обновить)"], "isController": false}, {"data": [1.0, 500, 1500, "05. Конфликт: параллельное обновление одного существа (id=17)"], "isController": true}, {"data": [1.0, 500, 1500, "99. Teardown: возврат БД в исходное состояние — SQL"], "isController": false}, {"data": [1.0, 500, 1500, "03. Редактирование существа"], "isController": true}, {"data": [1.0, 500, 1500, "POST /bookcreatures/17/edit (параллельное обновление)"], "isController": false}, {"data": [1.0, 500, 1500, "GET /import/history (история импорта)"], "isController": false}, {"data": [1.0, 500, 1500, "POST /bookcreatures/new (создать)"], "isController": false}, {"data": [0.25, 500, 1500, "POST /bookcreatures/4/delete (удалить)"], "isController": false}, {"data": [1.0, 500, 1500, "POST /import (загрузка import_jmeter.json)"], "isController": false}, {"data": [0.375, 500, 1500, "08. Импорт существ из JSON"], "isController": true}, {"data": [1.0, 500, 1500, "02. Создание существа"], "isController": true}, {"data": [1.0, 500, 1500, "01. Авторизация пользователя (JWT)"], "isController": true}, {"data": [0.25, 500, 1500, "07. Конфликт уникальности: параллельное создание с одинаковым именем"], "isController": true}, {"data": [1.0, 500, 1500, "POST /api/auth/login (получить JWT)"], "isController": false}, {"data": [0.25, 500, 1500, "POST /bookcreatures/10/delete (параллельное удаление)"], "isController": false}, {"data": [0.25, 500, 1500, "06. Конфликт: параллельное удаление одного существа (id=10)"], "isController": true}, {"data": [0.25, 500, 1500, "04. Удаление существа"], "isController": true}, {"data": [0.5, 500, 1500, "00a. Setup: сброс БД в исходное состояние — SQL"], "isController": false}, {"data": [0.25, 500, 1500, "POST /bookcreatures/new (одинаковое имя conflictName)"], "isController": false}]}, function(index, item){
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
    createTable($("#statisticsTable"), {"supportsControllersDiscrimination": true, "overall": {"data": ["Total", 38, 9, 23.68421052631579, 110.31578947368422, 42, 949, 75.5, 175.9, 226.04999999999785, 949.0, 8.603124292506227, 23.47884416742133, 3.942509055920308], "isController": false}, "titles": ["Label", "#Samples", "FAIL", "Error %", "Average", "Min", "Max", "Median", "90th pct", "95th pct", "99th pct", "Transactions/s", "Received", "Sent"], "items": [{"data": ["POST /bookcreatures/2/edit (обновить)", 4, 0, 0.0, 101.5, 65, 121, 110.0, 121.0, 121.0, 121.0, 21.62162162162162, 9.58614864864865, 10.472972972972974], "isController": false}, {"data": ["05. Конфликт: параллельное обновление одного существа (id=17)", 4, 0, 0.0, 100.25, 93, 116, 96.0, 116.0, 116.0, 116.0, 23.809523809523807, 10.556175595238095, 11.648995535714285], "isController": true}, {"data": ["99. Teardown: возврат БД в исходное состояние — SQL", 1, 0, 0.0, 42.0, 42, 42, 42.0, 42.0, 42.0, 42.0, 23.809523809523807, 0.0, 0.0], "isController": false}, {"data": ["03. Редактирование существа", 4, 0, 0.0, 102.75, 66, 125, 110.0, 125.0, 125.0, 125.0, 21.62162162162162, 9.58614864864865, 10.472972972972974], "isController": true}, {"data": ["POST /bookcreatures/17/edit (параллельное обновление)", 4, 0, 0.0, 68.75, 44, 96, 67.5, 96.0, 96.0, 96.0, 41.666666666666664, 18.473307291666668, 20.3857421875], "isController": false}, {"data": ["GET /import/history (история импорта)", 4, 0, 0.0, 87.75, 72, 122, 78.5, 122.0, 122.0, 122.0, 1.6214025131738954, 36.236129408188084, 0.5256890960680989], "isController": false}, {"data": ["POST /bookcreatures/new (создать)", 4, 0, 0.0, 102.25, 72, 143, 97.0, 143.0, 143.0, 143.0, 26.490066225165563, 11.744619205298013, 13.581332781456954], "isController": false}, {"data": ["POST /bookcreatures/4/delete (удалить)", 4, 3, 75.0, 62.0, 52, 91, 52.5, 91.0, 91.0, 91.0, 32.520325203252035, 13.536902947154472, 13.465447154471544], "isController": false}, {"data": ["POST /import (загрузка import_jmeter.json)", 4, 0, 0.0, 57.25, 46, 70, 56.5, 70.0, 70.0, 70.0, 1.6246953696181965, 0.6854183590576767, 1.5945496547522338], "isController": false}, {"data": ["08. Импорт существ из JSON", 4, 0, 0.0, 1374.25, 212, 2551, 1367.0, 2551.0, 2551.0, 2551.0, 1.539645881447267, 35.058518571978446, 2.010260296381832], "isController": true}, {"data": ["02. Создание существа", 4, 0, 0.0, 102.25, 72, 143, 97.0, 143.0, 143.0, 143.0, 26.490066225165563, 11.744619205298013, 13.581332781456954], "isController": true}, {"data": ["01. Авторизация пользователя (JWT)", 4, 0, 0.0, 252.75, 245, 259, 253.5, 259.0, 259.0, 259.0, 14.925373134328359, 8.176888992537313, 3.323227611940298], "isController": true}, {"data": ["07. Конфликт уникальности: параллельное создание с одинаковым именем", 4, 3, 75.0, 103.25, 87, 137, 94.5, 137.0, 137.0, 137.0, 24.242424242424242, 10.783617424242424, 12.357954545454545], "isController": true}, {"data": ["POST /api/auth/login (получить JWT)", 4, 0, 0.0, 177.75, 164, 188, 179.5, 188.0, 188.0, 188.0, 21.27659574468085, 11.656416223404255, 4.7373670212765955], "isController": false}, {"data": ["POST /bookcreatures/10/delete (параллельное удаление)", 4, 3, 75.0, 63.0, 42, 86, 62.0, 86.0, 86.0, 86.0, 46.51162790697674, 19.39498546511628, 19.304142441860467], "isController": false}, {"data": ["06. Конфликт: параллельное удаление одного существа (id=10)", 4, 3, 75.0, 90.0, 54, 107, 99.5, 107.0, 107.0, 107.0, 28.985507246376812, 12.086730072463768, 12.030117753623188], "isController": true}, {"data": ["04. Удаление существа", 4, 3, 75.0, 62.0, 52, 91, 52.5, 91.0, 91.0, 91.0, 32.520325203252035, 13.536902947154472, 13.465447154471544], "isController": true}, {"data": ["00a. Setup: сброс БД в исходное состояние — SQL", 1, 0, 0.0, 949.0, 949, 949, 949.0, 949.0, 949.0, 949.0, 1.053740779768177, 0.0, 0.0], "isController": false}, {"data": ["POST /bookcreatures/new (одинаковое имя conflictName)", 4, 3, 75.0, 80.0, 43, 121, 78.0, 121.0, 121.0, 121.0, 33.057851239669425, 14.70493285123967, 16.851756198347108], "isController": false}]}, function(index, item){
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
    createTable($("#errorsTable"), {"supportsControllersDiscrimination": false, "titles": ["Type of error", "Number of errors", "% in errors", "% in all samples"], "items": [{"data": ["404", 6, 66.66666666666667, 15.789473684210526], "isController": false}, {"data": ["409", 3, 33.333333333333336, 7.894736842105263], "isController": false}]}, function(index, item){
        switch(index){
            case 2:
            case 3:
                item = item.toFixed(2) + '%';
                break;
        }
        return item;
    }, [[1, 1]]);

        // Create top5 errors by sampler
    createTable($("#top5ErrorsBySamplerTable"), {"supportsControllersDiscrimination": false, "overall": {"data": ["Total", 38, 9, "404", 6, "409", 3, "", "", "", "", "", ""], "isController": false}, "titles": ["Sample", "#Samples", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors"], "items": [{"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": ["POST /bookcreatures/4/delete (удалить)", 4, 3, "404", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": ["POST /bookcreatures/10/delete (параллельное удаление)", 4, 3, "404", 3, "", "", "", "", "", "", "", ""], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": ["POST /bookcreatures/new (одинаковое имя conflictName)", 4, 3, "409", 3, "", "", "", "", "", "", "", ""], "isController": false}]}, function(index, item){
        return item;
    }, [[0, 0]], 0);

});
