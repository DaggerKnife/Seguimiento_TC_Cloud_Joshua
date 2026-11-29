import os
import io
import csv
import re
from datetime import datetime
import tkinter as tk
from tkinter import ttk, filedialog, messagebox, simpledialog

import fitz as pymupdf

MONTH_MAP = {
    'ENE': '01', 'FEB': '02', 'MAR': '03', 'ABR': '04',
    'MAY': '05', 'JUN': '06', 'JUL': '07', 'AGO': '08',
    'SEP': '09', 'OCT': '10', 'NOV': '11', 'DIC': '12'
}

def parse_date(date_str):
    if not date_str:
        return None
    date_str = date_str.strip().upper()
    for m_txt, m_num in MONTH_MAP.items():
        if m_txt in date_str:
            date_str = date_str.replace(m_txt, m_num)
            break
    parts = date_str.split('/')
    if len(parts) == 3:
        day, month, year = parts
        if len(year) == 2:
            year = '20' + year
        try:
            return datetime(int(year), int(month), int(day))
        except Exception:
            return None
    return None

def format_date(dt):
    if dt:
        return dt.strftime('%d/%m/%Y')
    return ''

def detect_bank(doc):
    p0_text = doc[0].get_text().upper()
    full_text = " ".join([p.get_text() for p in doc]).upper()

    if "BANCO RIPLEY" in p0_text or "TARJETA DE CRÉDITO BANCO RIPLEY" in p0_text or ("RIPLEY" in p0_text and "MASTERCARD" in p0_text):
        return "RIPLEY"
    if "BANCO FALABELLA" in p0_text or "CMR" in p0_text or "FPUNTOS" in p0_text:
        return "FALABELLA"
    if "SANTANDER" in p0_text or "WORLDMEMBER" in p0_text or "PINPASS" in p0_text:
        return "SANTANDER"
    if "DÓLARES-PREMIO" in full_text or "DOLARES-PREMIO" in full_text or "TRAVEL TIENDA" in full_text or "BANCO DE CHILE" in full_text:
        return "BANCO DE CHILE"
        
    if "BANCO RIPLEY" in full_text:
        return "RIPLEY"
    if "SANTANDER" in full_text:
        return "SANTANDER"
    if "FALABELLA" in full_text or "CMR" in full_text:
        return "FALABELLA"
    return "DESCONOCIDO"

def parse_ripley_pdf(doc):
    extracted_rows = []
    for page_num in range(len(doc)):
        page = doc[page_num]
        words = page.get_text('words')
        
        # En la hoja con resumen de pago (grafico), cortar antes de '3. INFORMACIÓN DE PAGO'
        # En las demas hojas de detalle (hojas 2, 3), la tabla se extiende hasta y=740
        info_pago = [w for w in words if 'INFORMACIÓN' in w[4] and w[1] > 400]
        max_y = info_pago[0][1] - 5 if info_pago else 740
        
        tw = [w for w in words if 425 <= w[1] <= max_y]
        
        lines_dict = {}
        for w in tw:
            y_val = round(w[1], 1)
            matched = None
            for k in lines_dict:
                if abs(k - y_val) < 3.5:
                    matched = k
                    break
            if matched is None:
                matched = y_val
                lines_dict[matched] = []
            lines_dict[matched].append(w)
            
        for y_coord in sorted(lines_dict.keys()):
            lw = sorted(lines_dict[y_coord], key=lambda x: x[0])
            full_line_text = ' '.join(w[4] for w in lw)
            
            if any(sec in full_line_text for sec in [
                '2.1. TOTAL', 'COMPRAS NACIONALES', 'COMPRAS INTERNACIONALES',
                'SIN MOVIMIENTO', 'OTROS MOVIMIENTOS', '2.2. PRODUCTOS',
                '2.3. CARGOS', '2.4. TRANSACCIONES NO FACTURADAS',
                'TOTAL OPERACIONES'
            ]):
                continue
                
            if full_line_text.strip() in ['RIPLEY', 'COMPRAS NACIONALES', 'COMPRAS INTERNACIONALES', 'OTROS MOVIMIENTOS']:
                continue

            date_words = [w[4] for w in lw if 110 <= w[0] <= 148 and re.match(r'^\d{2}/[A-Z]{3}/\d{2}$', w[4])]
            fecha_raw = date_words[0] if date_words else ''
            
            fecha_std = ''
            if fecha_raw:
                f_tmp = fecha_raw
                for m_txt, m_num in MONTH_MAP.items():
                    if m_txt in f_tmp:
                        f_tmp = f_tmp.replace(m_txt, m_num)
                        break
                p = f_tmp.split('/')
                if len(p) == 3:
                    fecha_std = f"{p[0]}/{p[1]}/20{p[2]}"
            elif 'COMISION MANT.' in full_line_text:
                fecha_std = ''
            else:
                continue

            # Descripcion (150 <= x0 <= 390)
            desc_words = [w[4] for w in lw if 150 <= w[0] <= 390]
            desc = ' '.join(desc_words).strip()
            
            # Boleta (400 <= x0 <= 435)
            boleta_words = [w[4] for w in lw if 400 <= w[0] <= 435]
            boleta = boleta_words[0] if boleta_words else ''

            # Montos basados en los limites de columnas reales
            m_op = [w[4] for w in lw if 440 <= w[0] <= 475]
            m_total = [w[4] for w in lw if 480 <= w[0] <= 515]
            c_words = [w[4] for w in lw if 516 <= w[0] <= 540]
            cm_words = [w[4] for w in lw if 542 <= w[0] <= 575]

            monto_cuota = cm_words[0] if cm_words else ''
            monto_total = m_total[0] if m_total else (m_op[0] if m_op else monto_cuota)
            
            cuota = '01/01'
            if c_words:
                c_val = c_words[0]
                if re.match(r'^\d{2}/\d{2}$', c_val):
                    cuota = c_val
                elif c_val in ['S/C', 'SC']:
                    cuota = '01/01'
                elif c_val.isdigit():
                    cuota = f"{int(c_val):02d}/--"

            if not monto_cuota and not monto_total:
                continue

            extracted_rows.append({
                'banco': 'Ripley',
                'fecha_raw': fecha_std or fecha_raw,
                'fecha_dt': parse_date(fecha_std or fecha_raw),
                'descripcion': desc,
                'boleta': boleta,
                'monto_op': monto_total,
                'monto_total': monto_total,
                'cuotas': cuota,
                'cargo_mes': monto_cuota
            })
    return extracted_rows

def parse_santander_pdf(doc):
    extracted_rows = []
    for page_num in range(len(doc)):
        page = doc[page_num]
        txt = page.get_text()
        
        # Saltar paginas que corresponden estrictamente al resumen general / evolucion de pagos
        if any(h in txt for h in [
            'III. INFORMACION DE PAGO', 'III.    INFORMACI',
            'EVOLUCION MONTOS FACTURADOS', 'EVOLUCI\xd3N MONTOS FACTURADOS',
            'EVOLUCIÓN MONTOS FACTURADOS', 'EVOLUCIN MONTOS FACTURADOS',
            'PAGOS CON RETRASO GENERARAN'
        ]):
            continue

        words = page.get_text('words')
        
        lines_dict = {}
        for w in words:
            y_val = round(w[1], 1)
            matched = None
            for k in lines_dict:
                if abs(k - y_val) < 3.5:
                    matched = k
                    break
            if matched is None:
                matched = y_val
                lines_dict[matched] = []
            lines_dict[matched].append(w)
            
        comprobante_found = False
        for y in sorted(lines_dict.keys()):
            lw = sorted(lines_dict[y], key=lambda x: x[0])
            full_line = ' '.join(w[4] for w in lw)
            
            # Cortar cualquier contenido en la parte inferior si llegamos al cupon de comprobante de pago
            if 'COMPROBANTE DE PAGO' in full_line:
                comprobante_found = True
            if comprobante_found:
                continue

            if any(h in full_line for h in [
                'PAGAR HASTA', 'FECHA ESTADO', 'PERIODO FACTURADO', 'PERÍODO', 'PERODO',
                'ESTADO DE CUENTA', 'I. INFORMACION',
                'TOTAL OPERACIONES', 'PRODUCTOS O SERVICIOS', 'CARGOS, COMISIONES',
                'INFORMACION COMPRAS EN CUOTAS', 'LUGAR DE', 'OPERACIÓN', 'OPERACIN',
                'CLIENTE', 'Timbre', 'Banco', 'NOMBRE'
            ]) and not re.search(r'\b\d{2}/\d{2}/\d{4}\b', full_line):
                continue
                
            if 'EMISOR' in full_line or 'CLIENTE' in full_line or 'Timbre' in full_line:
                continue

            date_match = re.search(r'\b(\d{2}/\d{2}/\d{4})\b', full_line)
            if not date_match:
                continue
                
            fecha = date_match.group(1)
            if any(h in full_line for h in ['PAGAR HASTA', 'FECHA ESTADO DE CUENTA', 'PERIODO FACTURADO', 'PERODO FACTURADO']):
                continue

            cuota_words = [w[4] for w in lw if 480 <= w[0] <= 535 and re.match(r'^\d{2}/\d{2}$', w[4])]
            cuota = cuota_words[0] if cuota_words else '01/01'

            amounts = re.findall(r'\$\s*(-?[\d\.]+)', full_line)
            if not amounts:
                continue

            if cuota != '01/01':
                desc_words = [w[4] for w in lw if 125 <= w[0] <= 270]
            else:
                desc_words = [
                    w[4] for w in lw 
                    if 125 <= w[0] <= 420 
                    and not w[4].startswith('$') 
                    and w[4] not in amounts 
                    and w[4] not in ['COMPRAS', 'P.A.T.']
                ]
            desc = ' '.join(desc_words).strip()

            if cuota != '01/01':
                if len(amounts) >= 3:
                    monto_total = amounts[0]
                    monto_cuota = amounts[-1]
                elif len(amounts) == 2:
                    monto_total = amounts[0]
                    monto_cuota = amounts[1]
                else:
                    monto_total = amounts[0]
                    monto_cuota = amounts[0]
            else:
                monto_total = amounts[0]
                monto_cuota = amounts[0]

            extracted_rows.append({
                'banco': 'Santander',
                'fecha_raw': fecha,
                'fecha_dt': parse_date(fecha),
                'descripcion': desc,
                'boleta': '',
                'monto_op': monto_total,
                'monto_total': monto_total,
                'cuotas': cuota,
                'cargo_mes': monto_cuota
            })
    return extracted_rows

def parse_falabella_pdf(doc):
    extracted_rows = []
    for page_num in range(len(doc)):
        page = doc[page_num]
        words = page.get_text('words')
        
        lines_dict = {}
        for w in words:
            y_val = round(w[1], 1)
            matched = None
            for k in lines_dict:
                if abs(k - y_val) < 3.5:
                    matched = k
                    break
            if matched is None:
                matched = y_val
                lines_dict[matched] = []
            lines_dict[matched].append(w)
            
        for y in sorted(lines_dict.keys()):
            if page_num == 1 and y > 300: # En pagina 2, solo la tabla de compras arriba del grafico
                continue
                
            lw = sorted(lines_dict[y], key=lambda x: x[0])
            full_line = ' '.join(w[4] for w in lw)
            
            if any(h in full_line for h in [
                'ESTADO DE CUENTA', 'CLIENTE ELITE', 'Cupón de pago', 'N° de Contrato',
                'Fecha Facturación', 'Pagar hasta', 'Monto total facturado', 'INFORMACIÓN GENERAL',
                'Cupo Total', 'Cupo Compras', 'Tasa Interés', 'CAE', 'Período Facturado',
                'PERÍODO ANTERIOR', 'Saldo adeudado', 'Lugar Operación', '2.1 Total Operaciones',
                'COMPRAS NACIONALES', 'CUPON DE PAGO', 'Fpuntos', 'Vencimiento próximos',
                'Evolución Montos', 'COSTO POR ATRASO', 'TASAS Y COMISIONES', 'COMPRAS INTERNACIONALES',
                'BIP POSTPAGO', 'OTROS', 'Productos o servicios', 'Cargos, Comisiones'
            ]) and not re.search(r'\b\d{2}/\d{2}/\d{4}\b', full_line):
                continue
                
            date_words = [w for w in lw if 100 <= w[0] <= 150 and re.match(r'^\d{2}/\d{2}/\d{4}$', w[4])]
            if not date_words:
                continue
                
            fecha = date_words[0][4]
            if any(fh in full_line for fh in ['Fecha Facturación', 'Pagar hasta', 'Período Facturación anterior', 'Período Facturado']):
                continue

            desc_words = [w[4] for w in lw if 150 < w[0] < 310]
            desc = ' '.join(desc_words)
            if not desc:
                continue

            cuota_words = [w[4] for w in lw if 440 <= w[0] <= 470 and re.match(r'^\d{2}/\d{2}$', w[4])]
            cuota = cuota_words[0] if cuota_words else '01/01'

            m_op = [w[4] for w in lw if 345 <= w[0] <= 390]
            m_mes = [w[4] for w in lw if 520 <= w[0] <= 565]

            monto_total = m_op[0] if m_op else ''
            monto_cuota = m_mes[0] if m_mes else monto_total

            extracted_rows.append({
                'banco': 'CMR Falabella',
                'fecha_raw': fecha,
                'fecha_dt': parse_date(fecha),
                'descripcion': desc,
                'boleta': '',
                'monto_op': monto_total,
                'monto_total': monto_total,
                'cuotas': cuota,
                'cargo_mes': monto_cuota
            })
    return extracted_rows

def parse_banco_chile_pdf(doc):
    extracted_rows = []
    for page_num in range(min(2, len(doc))):
        page = doc[page_num]
        words = page.get_text('words')
        
        lines_dict = {}
        for w in words:
            y_val = round(w[1], 1)
            matched = None
            for k in lines_dict:
                if abs(k - y_val) < 3.5:
                    matched = k
                    break
            if matched is None:
                matched = y_val
                lines_dict[matched] = []
            lines_dict[matched].append(w)
            
        for y in sorted(lines_dict.keys()):
            lw = sorted(lines_dict[y], key=lambda x: x[0])
            full_line = ' '.join(w[4] for w in lw)
            
            date_words = [w for w in lw if 95 <= w[0] <= 140 and re.match(r'^\d{2}/\d{2}/\d{2}$', w[4])]
            if not date_words:
                continue
                
            fecha = date_words[0][4]
            parts = fecha.split('/')
            if len(parts) == 3 and len(parts[2]) == 2:
                fecha_full = f"{parts[0]}/{parts[1]}/20{parts[2]}"
            else:
                fecha_full = fecha

            if any(h in full_line for h in ['PERIODO', 'ESTADO DE CUENTA', 'PAGAR HASTA']):
                continue

            cuota_words = [w[4] for w in lw if 500 <= w[0] <= 535 and re.match(r'^\d{2}/\d{2}$', w[4])]
            cuota = cuota_words[0] if cuota_words else '01/01'

            desc_words = [
                w[4] for w in lw 
                if 190 <= w[0] <= 370 
                and not w[4].startswith('$') 
                and w[4] not in ['TASA', 'INT.', 'INT', 'TASA.', '0,00%', '2,53%'] 
                and not re.match(r'^\d+,\d+%$', w[4])
            ]
            
            if not desc_words:
                desc_words = [
                    w[4] for w in lw 
                    if 140 <= w[0] <= 370 
                    and not re.match(r'^\d{12}$', w[4]) 
                    and not w[4].startswith('$')
                ]
                
            desc = ' '.join(desc_words).strip()
            for ciu in ['LASCONDES', 'LAS CONDES', 'SANTIAGO', 'HUECHURABA']:
                if desc.endswith(ciu):
                    desc = desc[:-len(ciu)].strip()

            amounts = re.findall(r'\$\s*(-?[\d\.]+)', full_line)
            if len(amounts) >= 3:
                monto_total = amounts[0]
                monto_cuota = amounts[-1]
            elif len(amounts) == 2:
                monto_total = amounts[0]
                monto_cuota = amounts[1]
            elif len(amounts) == 1:
                monto_total = amounts[0]
                monto_cuota = amounts[0]
            else:
                monto_total = ''
                monto_cuota = ''

            extracted_rows.append({
                'banco': 'Banco de Chile',
                'fecha_raw': fecha_full,
                'fecha_dt': parse_date(fecha_full),
                'descripcion': desc,
                'boleta': '',
                'monto_op': monto_total,
                'monto_total': monto_total,
                'cuotas': cuota,
                'cargo_mes': monto_cuota
            })
    return extracted_rows

def parse_any_pdf(pdf_path, password=None):
    doc = pymupdf.open(pdf_path)
    if doc.is_encrypted:
        if password:
            ok = doc.authenticate(password)
            if not ok:
                raise ValueError("Contraseña incorrecta para el PDF.")
        else:
            raise ValueError("PASSWORD_REQUIRED")

    bank = detect_bank(doc)
    if bank == 'RIPLEY':
        rows = parse_ripley_pdf(doc)
    elif bank == 'SANTANDER':
        rows = parse_santander_pdf(doc)
    elif bank == 'FALABELLA':
        rows = parse_falabella_pdf(doc)
    elif bank == 'BANCO DE CHILE':
        rows = parse_banco_chile_pdf(doc)
    else:
        # Intenta Ripley por defecto si no se detectó
        rows = parse_ripley_pdf(doc)

    return bank, rows


class MultiBankExtractorApp:
    def __init__(self, root):
        self.root = root
        self.root.title("Extractor de Estados de Cuenta Multi-Banco (Ripley / Santander / CMR Falabella)")
        self.root.geometry("1100x700")
        self.root.minsize(900, 600)
        
        self.primary_color = "#1a73e8"
        self.bg_color = "#f8f9fa"
        self.card_bg = "#ffffff"
        
        self.root.configure(bg=self.bg_color)
        
        self.pdf_path = None
        self.current_bank = "Auto"
        self.extracted_data = []
        self.cached_password = None
        
        self._setup_styles()
        self._build_ui()
        
    def _setup_styles(self):
        style = ttk.Style()
        style.theme_use('clam')
        style.configure("Treeview.Heading", font=('Segoe UI', 10, 'bold'), background="#f1f3f4", foreground="#202124")
        style.configure("Treeview", font=('Segoe UI', 9), rowheight=26)
        style.map("Treeview", background=[('selected', '#d2e3fc')], foreground=[('selected', '#174ea6')])
        
    def _build_ui(self):
        header_frame = tk.Frame(self.root, bg=self.primary_color, height=65)
        header_frame.pack(fill=tk.X, side=tk.TOP)
        header_frame.pack_propagate(False)
        
        lbl_title = tk.Label(
            header_frame, 
            text="Extractor de Tarjetas de Crédito Multi-Banco", 
            font=('Segoe UI', 16, 'bold'),
            fg="white", 
            bg=self.primary_color
        )
        lbl_title.pack(side=tk.LEFT, padx=20, pady=15)
        
        lbl_subtitle = tk.Label(
            header_frame, 
            text="Ripley Mastercard | Santander WorldMember | CMR Falabella | Banco de Chile Visa", 
            font=('Segoe UI', 10),
            fg="#e8f0fe", 
            bg=self.primary_color
        )
        lbl_subtitle.pack(side=tk.LEFT, padx=5, pady=18)

        control_frame = tk.Frame(self.root, bg=self.card_bg, bd=1, relief=tk.SOLID)
        control_frame.pack(fill=tk.X, padx=15, pady=12)
        
        btn_load = tk.Button(
            control_frame, 
            text="📂 Cargar PDF de Cartola", 
            command=self.select_pdf,
            font=('Segoe UI', 10, 'bold'),
            bg=self.primary_color, 
            fg="white",
            relief=tk.FLAT,
            padx=14, pady=6,
            cursor="hand2"
        )
        btn_load.pack(side=tk.LEFT, padx=10, pady=10)
        
        self.lbl_path = tk.Label(
            control_frame, 
            text="Ningún archivo seleccionado", 
            font=('Segoe UI', 9, 'italic'),
            fg="#5f6368", 
            bg=self.card_bg,
            anchor="w"
        )
        self.lbl_path.pack(side=tk.LEFT, fill=tk.X, expand=True, padx=10)
        
        self.btn_copy_csv = tk.Button(
            control_frame, 
            text="📋 Copiar como CSV", 
            command=self.copy_to_clipboard_csv,
            font=('Segoe UI', 10, 'bold'),
            bg="#34a853", 
            fg="white",
            relief=tk.FLAT,
            padx=12, pady=6,
            cursor="hand2",
            state=tk.DISABLED
        )
        self.btn_copy_csv.pack(side=tk.RIGHT, padx=10, pady=10)
        
        self.btn_save_csv = tk.Button(
            control_frame, 
            text="💾 Guardar CSV", 
            command=self.save_as_csv,
            font=('Segoe UI', 10),
            bg="#f1f3f4", 
            fg="#202124",
            relief=tk.FLAT,
            padx=12, pady=6,
            cursor="hand2",
            state=tk.DISABLED
        )
        self.btn_save_csv.pack(side=tk.RIGHT, padx=5, pady=10)
        
        self.stats_frame = tk.Frame(self.root, bg=self.bg_color)
        self.stats_frame.pack(fill=tk.X, padx=15, pady=(0, 5))
        
        self.lbl_stats = tk.Label(
            self.stats_frame,
            text="",
            font=('Segoe UI', 9, 'bold'),
            fg="#1a73e8",
            bg=self.bg_color
        )
        self.lbl_stats.pack(side=tk.LEFT)
        
        table_container = tk.Frame(self.root, bg=self.card_bg)
        table_container.pack(fill=tk.BOTH, expand=True, padx=15, pady=5)
        
        cols = ("idx", "banco", "fecha", "nombre", "monto", "cuotas", "monto_cuota", "auto")
        self.tree = ttk.Treeview(table_container, columns=cols, show='headings', selectmode='browse')
        
        self.tree.heading("idx", text="#")
        self.tree.heading("banco", text="Banco / Tarjeta")
        self.tree.heading("fecha", text="Fecha")
        self.tree.heading("nombre", text="Nombre / Descripción")
        self.tree.heading("monto", text="Monto Total")
        self.tree.heading("cuotas", text="Cuotas")
        self.tree.heading("monto_cuota", text="Monto Cuota")
        self.tree.heading("auto", text="Fecha Auto")
        
        self.tree.column("idx", width=40, anchor="center")
        self.tree.column("banco", width=110, anchor="center")
        self.tree.column("fecha", width=95, anchor="center")
        self.tree.column("nombre", width=300, anchor="w")
        self.tree.column("monto", width=100, anchor="e")
        self.tree.column("cuotas", width=70, anchor="center")
        self.tree.column("monto_cuota", width=100, anchor="e")
        self.tree.column("auto", width=95, anchor="center")
        
        scrollbar_y = ttk.Scrollbar(table_container, orient=tk.VERTICAL, command=self.tree.yview)
        scrollbar_x = ttk.Scrollbar(table_container, orient=tk.HORIZONTAL, command=self.tree.xview)
        self.tree.configure(yscrollcommand=scrollbar_y.set, xscrollcommand=scrollbar_x.set)
        
        scrollbar_y.pack(side=tk.RIGHT, fill=tk.Y)
        scrollbar_x.pack(side=tk.BOTTOM, fill=tk.X)
        self.tree.pack(fill=tk.BOTH, expand=True)

    def select_pdf(self):
        path = filedialog.askopenfilename(
            title="Seleccionar cartola en PDF",
            filetypes=[("Archivos PDF", "*.pdf"), ("Todos los archivos", "*.*")]
        )
        if not path:
            return
            
        self.pdf_path = path
        self.lbl_path.config(text=os.path.basename(path), fg="#202124", font=('Segoe UI', 9, 'bold'))
        self.process_pdf()

    def process_pdf(self):
        if not self.pdf_path:
            return
            
        try:
            bank, rows = parse_any_pdf(self.pdf_path, password=self.cached_password)
            self.current_bank = bank
            self.extracted_data = rows
            self.populate_table()
        except ValueError as e:
            if "PASSWORD_REQUIRED" in str(e) or "Contraseña incorrecta" in str(e):
                self._ask_password_and_retry(str(e))
            else:
                messagebox.showerror("Error de lectura", f"No se pudo procesar el archivo:\n{e}")
        except Exception as e:
            messagebox.showerror("Error inesperado", f"Ocurrió un error al procesar el PDF:\n{e}")

    def _ask_password_and_retry(self, err_msg):
        prompt_txt = "El PDF está protegido con contraseña.\nPor favor ingresa la clave (usualmente tu RUT sin puntos ni guión):"
        if "Contraseña incorrecta" in err_msg:
            prompt_txt = "Contraseña incorrecta.\nIngresa la clave nuevamente:"
            
        pwd = simpledialog.askstring("Contraseña requerida", prompt_txt, show='*')
        if pwd:
            self.cached_password = pwd
            self.process_pdf()
        else:
            self.lbl_stats.config(text="Procesamiento cancelado: PDF bloqueado.", fg="#d93025")

    def populate_table(self):
        for item in self.tree.get_children():
            self.tree.delete(item)
            
        if not self.extracted_data:
            self.lbl_stats.config(text="No se encontraron registros de transacciones.", fg="#d93025")
            self.btn_copy_csv.config(state=tk.DISABLED)
            self.btn_save_csv.config(state=tk.DISABLED)
            return

        total_cuotas = 0
        for i, row in enumerate(self.extracted_data, 1):
            fecha_display = format_date(row['fecha_dt']) if row['fecha_dt'] else row['fecha_raw']
            self.tree.insert("", tk.END, values=(
                i,
                row['banco'],
                fecha_display,
                row['descripcion'],
                row['monto_op'] or row['monto_total'],
                row['cuotas'],
                row['cargo_mes'],
                fecha_display
            ))
            if row['cuotas'] and row['cuotas'] != '01/01':
                total_cuotas += 1
                
        self.lbl_stats.config(
            text=f"Banco detectado: {self.current_bank} | Total transacciones: {len(self.extracted_data)} | Compras en Cuotas: {total_cuotas}",
            fg="#1a73e8"
        )
        self.btn_copy_csv.config(state=tk.NORMAL)
        self.btn_save_csv.config(state=tk.NORMAL)

    def _generate_csv_string(self):
        output = io.StringIO()
        writer = csv.writer(output, delimiter=';')
        writer.writerow(["#", "Banco", "Fecha", "Nombre / Descripción", "Monto", "Cuotas", "Monto Cuota", "Fecha Auto"])
        
        for i, row in enumerate(self.extracted_data, 1):
            fecha_str = format_date(row['fecha_dt']) if row['fecha_dt'] else row['fecha_raw']
            cuotas_val = row['cuotas'] or ''
            if cuotas_val and not cuotas_val.startswith("'"):
                cuotas_csv = f"'{cuotas_val}"
            else:
                cuotas_csv = cuotas_val
            writer.writerow([
                i,
                row['banco'],
                fecha_str,
                row['descripcion'],
                row['monto_op'] or row['monto_total'],
                cuotas_csv,
                row['cargo_mes'],
                fecha_str
            ])
        return output.getvalue()

    def copy_to_clipboard_csv(self):
        csv_str = self._generate_csv_string()
        self.root.clipboard_clear()
        self.root.clipboard_append(csv_str)
        self.root.update()
        messagebox.showinfo("Copiado", "¡Datos copiados al portapapeles en formato CSV compatible con Excel y Google Sheets!")

    def save_as_csv(self):
        if not self.extracted_data:
            return
        path = filedialog.asksaveasfilename(
            defaultextension=".csv",
            filetypes=[("Archivos CSV", "*.csv")],
            initialfile=f"transacciones_{self.current_bank.lower()}_{datetime.now().strftime('%Y%m%d')}.csv"
        )
        if not path:
            return
        try:
            with open(path, 'w', newline='', encoding='utf-8-sig') as f:
                f.write(self._generate_csv_string())
            messagebox.showinfo("Guardado", f"Archivo guardado exitosamente en:\n{path}")
        except Exception as e:
            messagebox.showerror("Error al guardar", f"No se pudo guardar el archivo:\n{e}")

if __name__ == "__main__":
    root = tk.Tk()
    app = MultiBankExtractorApp(root)
    root.mainloop()
