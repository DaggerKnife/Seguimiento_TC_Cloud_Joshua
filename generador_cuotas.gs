// function myFunction() {
  
//   // Obtener las hojas de origen y destino
//   var hojaOrigen = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Compras");
//   var hojaDestino = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("costos_real");

//   // Obtener los datos de la hoja de origen
//   var datos = hojaOrigen.getRange("A2:C").getValues();

//   // Crear un nuevo array para almacenar los datos duplicados
//   var datosDuplicados = [];

//   // Iterar sobre cada fila de datos
//   for (var i = 0; i < datos.length; i++) {
//     var codigo = datos[i][0]; // Columna A (código)
//     var cantidad = datos[i][2]; // Columna C (cantidad)

//     // Duplicar el código la cantidad de veces indicada
//     for (var j = 0; j < cantidad; j++) {
//       datosDuplicados.push([codigo]);
//     }
//   }

//   // Limpiar la hoja de destino antes de escribir los datos
//   hojaDestino.clearContents();

//   // Escribir los datos duplicados en la hoja de destino
//   hojaDestino.getRange(1, 1, datosDuplicados.length, 1).setValues(datosDuplicados);
// }


function myFunction() {
  // Obtener las hojas de origen y destino
  var hojaOrigen = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("SBase_Compras");
  var hojaDestino = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("Balance");

  // Obtener los datos de la hoja de origen
  var datos = hojaOrigen.getRange("A2:C").getValues();

  // Crear un nuevo array para almacenar los datos duplicados
  var datosDuplicados = [["CODIGO", "CUOTA"]]; // Agregar el encabezado

  // Iterar sobre cada fila de datos
  for (var i = 0; i < datos.length; i++) {
    var codigo = datos[i][0]; // Columna A (código)
    var cantidad = datos[i][2]; // Columna C (cantidad)
    var contador = 1; // Inicializar contador para la primera fila de cada código

    // Duplicar el código la cantidad de veces indicada
    for (var j = 0; j < cantidad; j++) {
      datosDuplicados.push([codigo, contador]);
      contador++;
    }
  }

  // Limpiar la hoja de destino antes de escribir los datos
  //hojaDestino.clearContents();

  // Escribir los datos duplicados en la hoja de destino
  hojaDestino.getRange(1, 1, datosDuplicados.length, datosDuplicados[0].length).setValues(datosDuplicados);
}