import os
import io
import csv
import re
from datetime import datetime
import tkinter as tk
from tkinter import ttk, filedialog, messagebox, simpledialog

try:
    import pymupdf
except ImportError:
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

def parse_ripley_pdf(pdf_path, password=None):
    doc = pymupdf.open(pdf_path)
    if doc.is_encrypted:
        if password:
            ok = doc.authenticate(password)
            if not ok:
                raise ValueError("Contraseña incorrecta para el PDF.")
        else:
            raise ValueError("PASSWORD_REQUIRED")

    extracted_rows = []
    
    for page in doc:
        words = page.get_text('words')
        tw = [w for w in words if 425 <= w[1] <= 575]
        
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
            
            # Filter section headers
            if any(sec in full_line_text for sec in [
                '2.1. TOTAL OPERACIONES', 'COMPRAS NACIONALES', 'COMPRAS INTERNACIONALES',
                'SIN MOVIMIENTO', 'OTROS MOVIMIENTOS', '2.2. PRODUCTOS O SERVICIOS',
                '2.3. CARGOS, COMISIONES', '2.4. TRANSACCIONES NO FACTURADAS',
                'TOTAL OPERACIONES'
            ]) and not re.search(r'\d{2}/[A-Z]{3}/\d{2}', full_line_text):
                continue
                
            if full_line_text.strip() in ['RIPLEY', 'COMPRAS NACIONALES', 'COMPRAS INTERNACIONALES', 'OTROS MOVIMIENTOS']:
                continue

            fecha_words = []
            desc_words = []
            boleta_words = []
            monto_op_words = []
            monto_total_words = []
            cuota_words = []
            cargo_mes_words = []
            
            for w in lw:
                x0 = w[0]
                txt = w[4]
                if 110 <= x0 <= 148:
                    fecha_words.append(txt)
                elif 149 <= x0 <= 400:
                    desc_words.append(txt)
                elif 401 <= x0 <= 440:
                    boleta_words.append(txt)
                elif 441 <= x0 <= 475:
                    monto_op_words.append(txt)
                elif 476 <= x0 <= 516:
                    monto_total_words.append(txt)
                elif 517 <= x0 <= 540:
                    cuota_words.append(txt)
                elif 541 <= x0 <= 578:
                    cargo_mes_words.append(txt)
                    
            fecha_raw = ' '.join(fecha_words).strip()
            desc_raw = ' '.join(desc_words).strip()
            boleta_raw = ' '.join(boleta_words).strip()
            monto_op_raw = ' '.join(monto_op_words).strip()
            monto_total_raw = ' '.join(monto_total_words).strip()
            cuota_raw = ' '.join(cuota_words).strip()
            cargo_mes_raw = ' '.join(cargo_mes_words).strip()
            
            if not desc_raw and not monto_total_raw and not cargo_mes_raw:
                continue

            # Skip lines with no amounts (like unbilled transactions without amount)
            if not monto_total_raw and not cargo_mes_raw:
                continue

            monto = monto_total_raw or monto_op_raw or cargo_mes_raw
            cuotas = cuota_raw if cuota_raw else 'S/C'
            monto_cuota = cargo_mes_raw if cargo_mes_raw else monto_total_raw
            
            extracted_rows.append({
                'fecha_raw': fecha_raw,
                'fecha_dt': parse_date(fecha_raw) if fecha_raw else None,
                'nombre': desc_raw,
                'boleta': boleta_raw,
                'monto': monto,
                'cuotas': cuotas,
                'monto_cuota': monto_cuota
            })
            
    # Find highest purchase date
    max_dt = None
    for r in extracted_rows:
        if r['fecha_dt']:
            if max_dt is None or r['fecha_dt'] > max_dt:
                max_dt = r['fecha_dt']
                
    # Assign max_dt to items lacking date (e.g. COMISION MANT.)
    for r in extracted_rows:
        if not r['fecha_dt']:
            r['fecha_dt'] = max_dt
            r['fecha'] = format_date(max_dt)
            r['fecha_asignada_auto'] = True
        else:
            r['fecha'] = format_date(r['fecha_dt'])
            r['fecha_asignada_auto'] = False
            
    return extracted_rows, max_dt


class RipleyExtractorApp:
    def __init__(self, root):
        self.root = root
        self.root.title("Extractor de Cartola Ripley - TC")
        self.root.geometry("1000x650")
        self.root.minsize(800, 500)
        
        self.extracted_data = []
        self.current_pdf_path = ""
        
        self._setup_style()
        self._build_ui()
        
    def _setup_style(self):
        style = ttk.Style()
        style.theme_use('clam')
        
        # Colors
        self.bg_color = "#f4f6f9"
        self.card_bg = "#ffffff"
        self.primary_color = "#1a73e8"
        self.text_color = "#202124"
        
        self.root.configure(bg=self.bg_color)
        
        style.configure("Treeview.Heading", font=('Segoe UI', 10, 'bold'), background="#e8eaed", foreground="#202124")
        style.configure("Treeview", font=('Segoe UI', 9), rowheight=26)
        style.map("Treeview", background=[('selected', '#d2e3fc')], foreground=[('selected', '#174ea6')])
        
    def _build_ui(self):
        # Header frame
        header_frame = tk.Frame(self.root, bg=self.primary_color, height=65)
        header_frame.pack(fill=tk.X, side=tk.TOP)
        header_frame.pack_propagate(False)
        
        lbl_title = tk.Label(
            header_frame, 
            text="Extractor de Movimientos Ripley Mastercard", 
            font=('Segoe UI', 16, 'bold'),
            fg="white", 
            bg=self.primary_color
        )
        lbl_title.pack(side=tk.LEFT, padx=20, pady=15)
        
        lbl_subtitle = tk.Label(
            header_frame, 
            text="Extracción de compras, pagos, cuotas y comisiones", 
            font=('Segoe UI', 10),
            fg="#e8f0fe", 
            bg=self.primary_color
        )
        lbl_subtitle.pack(side=tk.LEFT, padx=5, pady=18)

        # Control Panel frame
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
        
        # Actions frame on right of control panel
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
        
        # Stats bar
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
        
        # Table frame
        table_container = tk.Frame(self.root, bg=self.card_bg)
        table_container.pack(fill=tk.BOTH, expand=True, padx=15, pady=5)
        
        cols = ("idx", "fecha", "nombre", "monto", "cuotas", "monto_cuota", "auto")
        self.tree = ttk.Treeview(table_container, columns=cols, show='headings', selectmode='browse')
        
        self.tree.heading("idx", text="#")
        self.tree.heading("fecha", text="Fecha")
        self.tree.heading("nombre", text="Nombre / Descripción")
        self.tree.heading("monto", text="Monto")
        self.tree.heading("cuotas", text="Cuotas")
        self.tree.heading("monto_cuota", text="Monto Cuota")
        self.tree.heading("auto", text="Fecha Auto")
        
        self.tree.column("idx", width=40, anchor="center")
        self.tree.column("fecha", width=95, anchor="center")
        self.tree.column("nombre", width=380, anchor="w")
        self.tree.column("monto", width=110, anchor="e")
        self.tree.column("cuotas", width=70, anchor="center")
        self.tree.column("monto_cuota", width=110, anchor="e")
        self.tree.column("auto", width=90, anchor="center")
        
        # Scrollbars
        vsb = ttk.Scrollbar(table_container, orient="vertical", command=self.tree.yview)
        hsb = ttk.Scrollbar(table_container, orient="horizontal", command=self.tree.xview)
        self.tree.configure(yscrollcommand=vsb.set, xscrollcommand=hsb.set)
        
        vsb.pack(side=tk.RIGHT, fill=tk.Y)
        hsb.pack(side=tk.BOTTOM, fill=tk.X)
        self.tree.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)

        # Status Bar
        self.status_bar = tk.Label(
            self.root, 
            text="Listo. Selecciona el PDF para comenzar.", 
            font=('Segoe UI', 9),
            bd=1, relief=tk.SUNKEN, anchor=tk.W,
            bg="#e8eaed", fg="#3c4043",
            padx=10, pady=3
        )
        self.status_bar.pack(side=tk.BOTTOM, fill=tk.X)
        
    def select_pdf(self):
        initial_dir = "C:/Users/Dagge/Proyectos Data/Seguimiento_TC"
        if not os.path.exists(initial_dir):
            initial_dir = os.getcwd()
            
        file_path = filedialog.askopenfilename(
            title="Seleccionar cartola Ripley (PDF)",
            initialdir=initial_dir,
            filetypes=[("Archivos PDF", "*.pdf"), ("Todos los archivos", "*.*")]
        )
        if file_path:
            self.process_pdf(file_path)
            
    def process_pdf(self, file_path, password=None):
        self.current_pdf_path = file_path
        self.lbl_path.config(text=os.path.basename(file_path), fg="#202124")
        
        try:
            rows, max_date = parse_ripley_pdf(file_path, password=password)
            self.display_data(rows, max_date)
            self.status_bar.config(text=f"Procesado con éxito: {len(rows)} movimientos extraídos.")
        except ValueError as e:
            if str(e) == "PASSWORD_REQUIRED" or "Contraseña incorrecta" in str(e):
                pwd = simpledialog.askstring(
                    "Contraseña requerida", 
                    "Este archivo PDF está protegido con contraseña.\nPor favor ingrese la contraseña:", 
                    show='*'
                )
                if pwd is not None:
                    self.process_pdf(file_path, password=pwd)
                else:
                    self.status_bar.config(text="Operación cancelada por el usuario (sin contraseña).")
            else:
                messagebox.showerror("Error al procesar", str(e))
                self.status_bar.config(text="Error al procesar el archivo.")
        except Exception as e:
            messagebox.showerror("Error", f"Ocurrió un error inesperado:\n{str(e)}")
            self.status_bar.config(text="Error inesperado.")

    def display_data(self, rows, max_date):
        self.extracted_data = rows
        for item in self.tree.get_children():
            self.tree.delete(item)
            
        for i, r in enumerate(rows, 1):
            auto_str = "Sí (Max)" if r['fecha_asignada_auto'] else "No"
            self.tree.insert(
                "", tk.END,
                values=(i, r['fecha'], r['nombre'], r['monto'], r['cuotas'], r['monto_cuota'], auto_str)
            )
            
        max_str = format_date(max_date) if max_date else "N/A"
        self.lbl_stats.config(
            text=f"Total Registros: {len(rows)}  |  Fecha más alta detectada (para cobros sin fecha): {max_str}"
        )
        
        self.btn_copy_csv.config(state=tk.NORMAL)
        self.btn_save_csv.config(state=tk.NORMAL)

    def generate_csv_string(self):
        output = io.StringIO()
        writer = csv.writer(output, delimiter=';', lineterminator='\n')
        # CSV Headers
        writer.writerow(["Fecha", "Nombre", "Monto", "Cuotas", "Monto Cuota", "Fecha Asignada Auto"])
        for r in self.extracted_data:
            writer.writerow([
                r['fecha'],
                r['nombre'],
                r['monto'],
                r['cuotas'],
                r['monto_cuota'],
                "SI" if r['fecha_asignada_auto'] else "NO"
            ])
        return output.getvalue()

    def copy_to_clipboard_csv(self):
        if not self.extracted_data:
            return
        csv_str = self.generate_csv_string()
        self.root.clipboard_clear()
        self.root.clipboard_append(csv_str)
        self.root.update()
        messagebox.showinfo("Copiado", "¡La tabla se ha copiado al portapapeles en formato CSV (delimitado por ';')!")
        self.status_bar.config(text="Datos copiados al portapapeles.")

    def save_as_csv(self):
        if not self.extracted_data:
            return
        initial_file = "movimientos_ripley.csv"
        if self.current_pdf_path:
            initial_file = os.path.splitext(os.path.basename(self.current_pdf_path))[0] + "_movimientos.csv"
            
        save_path = filedialog.asksaveasfilename(
            title="Guardar como CSV",
            initialfile=initial_file,
            defaultextension=".csv",
            filetypes=[("Archivos CSV", "*.csv"), ("Todos los archivos", "*.*")]
        )
        if save_path:
            try:
                csv_str = self.generate_csv_string()
                with open(save_path, 'w', encoding='utf-8-sig') as f:
                    f.write(csv_str)
                messagebox.showinfo("Guardado", f"Archivo guardado exitosamente en:\n{save_path}")
                self.status_bar.config(text=f"CSV guardado en: {save_path}")
            except Exception as e:
                messagebox.showerror("Error al guardar", f"No se pudo guardar el archivo:\n{str(e)}")

def main():
    root = tk.Tk()
    app = RipleyExtractorApp(root)
    root.mainloop()

if __name__ == "__main__":
    main()
