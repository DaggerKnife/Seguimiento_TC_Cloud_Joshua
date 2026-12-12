package cl.joshua.seguimientotc.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LocalCacheDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "seguimiento_tc_cache.db"
        private const val DB_VERSION = 1

        private const val T_COMPRAS = "compras"
        private const val T_CUOTAS = "cuotas"
        private const val T_DICTS = "diccionarios"
        private const val T_META = "sync_meta"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $T_COMPRAS (
                id_compra TEXT PRIMARY KEY,
                fecha TEXT,
                ubicacion TEXT,
                nombre TEXT,
                monto_total REAL,
                cuotas_totales INTEGER,
                monto_cuota REAL,
                tipo TEXT,
                banco TEXT,
                comprador TEXT,
                meses_gracia INTEGER,
                categoria TEXT,
                fecha_registro TEXT,
                sub_categoria TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $T_CUOTAS (
                id_cuota TEXT PRIMARY KEY,
                id_compra TEXT,
                numero_cuota INTEGER,
                monto REAL,
                fecha_vencimiento TEXT,
                estado TEXT,
                fecha_pago TEXT,
                nombre_transaccion TEXT,
                comprador TEXT,
                banco TEXT,
                categoria TEXT,
                sub_categoria TEXT,
                cuotas_totales INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $T_DICTS (
                id TEXT PRIMARY KEY,
                tipo TEXT,
                valor TEXT,
                habilitado TEXT,
                icono TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $T_META (
                id INTEGER PRIMARY KEY,
                api_version TEXT,
                env TEXT,
                read_only INTEGER,
                sheet_name TEXT,
                sheet_id_suffix TEXT,
                server_time TEXT,
                total_compras INTEGER,
                total_cuotas INTEGER,
                total_diccionarios INTEGER,
                last_sync_millis INTEGER
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $T_COMPRAS")
        db.execSQL("DROP TABLE IF EXISTS $T_CUOTAS")
        db.execSQL("DROP TABLE IF EXISTS $T_DICTS")
        db.execSQL("DROP TABLE IF EXISTS $T_META")
        onCreate(db)
    }

    fun replaceSnapshot(snapshot: AppSnapshot) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(T_COMPRAS, null, null)
            db.delete(T_CUOTAS, null, null)
            db.delete(T_DICTS, null, null)
            db.delete(T_META, null, null)

            for (c in snapshot.compras) {
                val cv = ContentValues().apply {
                    put("id_compra", c.idCompra)
                    put("fecha", c.fecha)
                    put("ubicacion", c.ubicacion)
                    put("nombre", c.nombre)
                    put("monto_total", c.montoTotal)
                    put("cuotas_totales", c.cuotasTotales)
                    put("monto_cuota", c.montoCuota)
                    put("tipo", c.tipo)
                    put("banco", c.banco)
                    put("comprador", c.comprador)
                    put("meses_gracia", c.mesesGracia)
                    put("categoria", c.categoria)
                    put("fecha_registro", c.fechaRegistro)
                    put("sub_categoria", c.subCategoria)
                }
                db.insertWithOnConflict(T_COMPRAS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            for (q in snapshot.cuotas) {
                val cv = ContentValues().apply {
                    put("id_cuota", q.idCuota)
                    put("id_compra", q.idCompra)
                    put("numero_cuota", q.numeroCuota)
                    put("monto", q.monto)
                    put("fecha_vencimiento", q.fechaVencimiento)
                    put("estado", q.estado)
                    put("fecha_pago", q.fechaPago)
                    put("nombre_transaccion", q.nombreTransaccion)
                    put("comprador", q.comprador)
                    put("banco", q.banco)
                    put("categoria", q.categoria)
                    put("sub_categoria", q.subCategoria)
                    put("cuotas_totales", q.cuotasTotales)
                }
                db.insertWithOnConflict(T_CUOTAS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            for (d in snapshot.diccionarios) {
                val cv = ContentValues().apply {
                    put("id", d.id)
                    put("tipo", d.tipo)
                    put("valor", d.valor)
                    put("habilitado", d.habilitado)
                    put("icono", d.icono)
                }
                db.insertWithOnConflict(T_DICTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            val meta = snapshot.meta
            val metaCv = ContentValues().apply {
                put("id", 1)
                put("api_version", meta?.apiVersion.orEmpty())
                put("env", meta?.env.orEmpty())
                put("read_only", if (meta?.readOnly != false) 1 else 0)
                put("sheet_name", meta?.sheetName.orEmpty())
                put("sheet_id_suffix", meta?.sheetIdSuffix.orEmpty())
                put("server_time", meta?.serverTime.orEmpty())
                put("total_compras", meta?.totalCompras ?: snapshot.compras.size)
                put("total_cuotas", meta?.totalCuotas ?: snapshot.cuotas.size)
                put("total_diccionarios", meta?.totalDiccionarios ?: snapshot.diccionarios.size)
                put("last_sync_millis", snapshot.lastSyncMillis)
            }
            db.insertWithOnConflict(T_META, null, metaCv, SQLiteDatabase.CONFLICT_REPLACE)

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadSnapshot(): AppSnapshot {
        val db = readableDatabase
        val compras = mutableListOf<Compra>()
        db.rawQuery("SELECT * FROM $T_COMPRAS ORDER BY fecha DESC", null).use { cur ->
            while (cur.moveToNext()) {
                compras.add(
                    Compra(
                        idCompra = cur.getString(0).orEmpty(),
                        fecha = cur.getString(1).orEmpty(),
                        ubicacion = cur.getString(2).orEmpty(),
                        nombre = cur.getString(3).orEmpty(),
                        montoTotal = cur.getDouble(4),
                        cuotasTotales = cur.getInt(5),
                        montoCuota = cur.getDouble(6),
                        tipo = cur.getString(7).orEmpty(),
                        banco = cur.getString(8).orEmpty(),
                        comprador = cur.getString(9).orEmpty(),
                        mesesGracia = cur.getInt(10),
                        categoria = cur.getString(11).orEmpty(),
                        fechaRegistro = cur.getString(12).orEmpty(),
                        subCategoria = cur.getString(13).orEmpty()
                    )
                )
            }
        }

        val cuotas = mutableListOf<Cuota>()
        db.rawQuery("SELECT * FROM $T_CUOTAS ORDER BY fecha_vencimiento DESC", null).use { cur ->
            while (cur.moveToNext()) {
                cuotas.add(
                    Cuota(
                        idCuota = cur.getString(0).orEmpty(),
                        idCompra = cur.getString(1).orEmpty(),
                        numeroCuota = cur.getInt(2),
                        monto = cur.getDouble(3),
                        fechaVencimiento = cur.getString(4).orEmpty(),
                        estado = cur.getString(5).orEmpty(),
                        fechaPago = cur.getString(6).orEmpty(),
                        nombreTransaccion = cur.getString(7).orEmpty(),
                        comprador = cur.getString(8).orEmpty(),
                        banco = cur.getString(9).orEmpty(),
                        categoria = cur.getString(10).orEmpty(),
                        subCategoria = cur.getString(11).orEmpty(),
                        cuotasTotales = cur.getInt(12)
                    )
                )
            }
        }

        val dicts = mutableListOf<DiccionarioItem>()
        db.rawQuery("SELECT * FROM $T_DICTS ORDER BY tipo ASC, valor ASC", null).use { cur ->
            while (cur.moveToNext()) {
                dicts.add(
                    DiccionarioItem(
                        id = cur.getString(0).orEmpty(),
                        tipo = cur.getString(1).orEmpty(),
                        valor = cur.getString(2).orEmpty(),
                        habilitado = cur.getString(3).orEmpty(),
                        icono = cur.getString(4).orEmpty()
                    )
                )
            }
        }

        var meta: ApiMeta? = null
        var lastSync = 0L
        db.rawQuery("SELECT * FROM $T_META WHERE id = 1", null).use { cur ->
            if (cur.moveToFirst()) {
                meta = ApiMeta(
                    apiVersion = cur.getString(1).orEmpty(),
                    env = cur.getString(2).orEmpty(),
                    readOnly = cur.getInt(3) == 1,
                    sheetName = cur.getString(4).orEmpty(),
                    sheetIdSuffix = cur.getString(5).orEmpty(),
                    serverTime = cur.getString(6).orEmpty(),
                    totalCompras = cur.getInt(7),
                    totalCuotas = cur.getInt(8),
                    totalDiccionarios = cur.getInt(9)
                )
                lastSync = cur.getLong(10)
            }
        }

        return AppSnapshot(
            compras = compras,
            cuotas = cuotas,
            diccionarios = dicts,
            meta = meta,
            lastSyncMillis = lastSync
        )
    }

    fun clearAll() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(T_COMPRAS, null, null)
            db.delete(T_CUOTAS, null, null)
            db.delete(T_DICTS, null, null)
            db.delete(T_META, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
