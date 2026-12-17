import { useCallback, useEffect, useState } from "react";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

function formatVnd(amount) {
  if (amount === null || amount === undefined) return "-";
  return `${Number(amount).toLocaleString("vi-VN")} VND`;
}

async function requestJson(url, options = {}) {
  const res = await fetch(url, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) {
    throw new Error(data?.error || `HTTP ${res.status}`);
  }
  return data;
}

export default function App() {
  const [today, setToday] = useState("...");
  const [stays, setStays] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [statusFilter, setStatusFilter] = useState("");
  const [petNameFilter, setPetNameFilter] = useState("");
  const [reportDate, setReportDate] = useState("2026-12-26");
  const [report, setReport] = useState(null);
  const [banner, setBanner] = useState(null);

  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [newDate, setNewDate] = useState("");
  const [completeTarget, setCompleteTarget] = useState(null);
  const [loyaltyCode, setLoyaltyCode] = useState("");
  const [historyModal, setHistoryModal] = useState(null);

  const loadStays = useCallback(async (pet = petNameFilter, status = statusFilter) => {
    const params = new URLSearchParams();
    if (pet.trim()) params.set("petName", pet);
    if (status) params.set("status", status);
    const qs = params.toString();
    const data = await requestJson(`/api/stays${qs ? `?${qs}` : ""}`);
    setStays(data);
  }, [petNameFilter, statusFilter]);

  const loadReport = useCallback(async (dateValue = reportDate) => {
    const data = await requestJson(`/api/reports/daily?date=${encodeURIComponent(dateValue)}`);
    setReport(data);
  }, [reportDate]);

  useEffect(() => {
    requestJson("/api/health")
      .then((data) => setToday(data.today || "2026-12-20"))
      .catch(() => setBanner({ type: "err", text: "Chưa kết nối được Backend tại cổng 8080." }));

    loadStays("", "").catch((err) => setBanner({ type: "err", text: err.message }));
    loadReport("2026-12-26").catch(() => {});
  }, []);

  async function handleCreateStay(e) {
    e.preventDefault();
    try {
      const created = await requestJson("/api/stays", {
        method: "POST",
        body: JSON.stringify({
          ...form,
          nights: Number(form.nights),
        }),
      });
      setBanner({
        type: "ok",
        text: `Đã tạo đơn #${created.id} cho ${created.petName} (${formatVnd(created.totalPrice)}).`,
      });
      setForm(INITIAL_FORM);
      await loadStays();
      if (report && report.date === created.checkInDate) {
        await loadReport(report.date);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleFilter() {
    try {
      await loadStays();
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleResetFilter() {
    setPetNameFilter("");
    setStatusFilter("");
    try {
      await loadStays("", "");
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCancelStay(stay) {
    try {
      const updated = await requestJson(`/api/stays/${stay.id}/cancel`, { method: "POST" });
      setBanner({ type: "ok", text: `Đã huỷ đơn #${updated.id} (${updated.petName}).` });
      await loadStays();
      if (report && report.date === updated.checkInDate) {
        await loadReport(report.date);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleRescheduleSubmit(e) {
    e.preventDefault();
    if (!rescheduleTarget) return;
    try {
      const res = await requestJson(`/api/stays/${rescheduleTarget.id}/reschedule`, {
        method: "POST",
        body: JSON.stringify({ newDate }),
      });
      setBanner({
        type: "ok",
        text: `Đổi lịch đơn #${res.stay.id} sang ${res.stay.checkInDate} thành công (Phí: ${formatVnd(res.fee)}).`,
      });
      setHistoryModal({ stay: res.stay, logs: res.history });
      setRescheduleTarget(null);
      setNewDate("");
      await loadStays();
      if (report) {
        await loadReport(report.date);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(stay) {
    try {
      const logs = await requestJson(`/api/stays/${stay.id}/reschedules`);
      setHistoryModal({ stay, logs });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCompleteSubmit(e) {
    e.preventDefault();
    if (!completeTarget) return;
    try {
      const updated = await requestJson(`/api/stays/${completeTarget.id}/complete`, {
        method: "POST",
        body: JSON.stringify({ loyaltyCode: loyaltyCode.trim() || null }),
      });
      setBanner({
        type: "ok",
        text: `Hoàn tất đơn #${updated.id} — Giảm giá: ${formatVnd(updated.discount)}, Thực thu: ${formatVnd(updated.finalAmount)}.`,
      });
      setCompleteTarget(null);
      setLoyaltyCode("");
      await loadStays();
      if (report && report.date === updated.checkInDate) {
        await loadReport(report.date);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewReport() {
    try {
      await loadReport(reportDate);
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
      <div className="meta">Ngày hệ thống (TODAY): {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn lưu trú mới</h3>
        <form className="form-grid" onSubmit={handleCreateStay}>
          <input
            placeholder="Tên thú cưng"
            value={form.petName}
            onChange={(e) => setForm({ ...form, petName: e.target.value })}
            required
          />
          <input
            placeholder="Tên chủ nuôi"
            value={form.ownerName}
            onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
            required
          />
          <select
            value={form.kennelType}
            onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
          >
            <option value="SMALL">Chuồng SMALL (200.000/đêm)</option>
            <option value="LARGE">Chuồng LARGE (250.000/đêm)</option>
          </select>
          <input
            type="date"
            value={form.checkInDate}
            onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            required
          />
          <input
            type="number"
            min="1"
            max="30"
            value={form.nights}
            onChange={(e) => setForm({ ...form, nights: e.target.value })}
            required
          />
          <button type="submit">Đặt lịch</button>
        </form>
      </div>

      {rescheduleTarget && (
        <div className="card action-panel">
          <h3>
            Đổi ngày nhận chuồng — Đơn #{rescheduleTarget.id} ({rescheduleTarget.petName}, ngày cũ:{" "}
            {rescheduleTarget.checkInDate})
          </h3>
          <form className="filter-row" onSubmit={handleRescheduleSubmit}>
            <input
              type="date"
              value={newDate}
              onChange={(e) => setNewDate(e.target.value)}
              required
            />
            <button type="submit">Xác nhận đổi lịch</button>
            <button
              type="button"
              className="secondary"
              onClick={() => {
                setRescheduleTarget(null);
                setNewDate("");
              }}
            >
              Đóng
            </button>
          </form>
        </div>
      )}

      {completeTarget && (
        <div className="card action-panel">
          <h3>
            Hoàn tất đơn #{completeTarget.id} ({completeTarget.petName} — {completeTarget.nights} đêm)
          </h3>
          <form className="filter-row" onSubmit={handleCompleteSubmit}>
            <input
              placeholder="Mã ưu đãi (vd: PAW10, để trống nếu không có)"
              value={loyaltyCode}
              onChange={(e) => setLoyaltyCode(e.target.value)}
            />
            <button type="submit">Xác nhận thanh toán</button>
            <button
              type="button"
              className="secondary"
              onClick={() => {
                setCompleteTarget(null);
                setLoyaltyCode("");
              }}
            >
              Đóng
            </button>
          </form>
        </div>
      )}

      {historyModal && (
        <div className="card action-panel">
          <div className="panel-header">
            <h3>
              Lịch sử đổi lịch — Đơn #{historyModal.stay.id} ({historyModal.stay.petName})
            </h3>
            <button type="button" className="secondary" onClick={() => setHistoryModal(null)}>
              Đóng
            </button>
          </div>
          {historyModal.logs.length === 0 ? (
            <p className="muted">Đơn này chưa có lần đổi lịch nào.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Ngày cũ</th>
                  <th>Ngày mới</th>
                  <th>Báo trước (ngày)</th>
                  <th>Phí đổi</th>
                  <th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyModal.logs.map((log, idx) => (
                  <tr key={log.id}>
                    <td>{idx + 1}</td>
                    <td>{log.oldDate}</td>
                    <td>{log.newDate}</td>
                    <td>{log.daysBefore}</td>
                    <td>{formatVnd(log.fee)}</td>
                    <td>{log.rescheduledAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Danh sách đơn lưu trú</h3>
        <div className="filter-row">
          <input
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
          />
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="button" onClick={handleFilter}>
            Lọc
          </button>
          <button type="button" className="secondary" onClick={handleResetFilter}>
            Đặt lại
          </button>
        </div>

        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Thú cưng</th>
              <th>Chủ nuôi</th>
              <th>Chuồng</th>
              <th>Ngày nhận</th>
              <th>Số đêm</th>
              <th>Tổng tiền</th>
              <th>Phí đổi</th>
              <th>Số lần đổi</th>
              <th>Giảm giá / Thực thu</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {stays.length === 0 ? (
              <tr>
                <td colSpan="12">Không có đơn lưu trú phù hợp.</td>
              </tr>
            ) : (
              stays.map((stay) => (
                <tr key={stay.id}>
                  <td>{stay.id}</td>
                  <td>{stay.petName}</td>
                  <td>{stay.ownerName}</td>
                  <td>{stay.kennelType}</td>
                  <td>{stay.checkInDate}</td>
                  <td>{stay.nights}</td>
                  <td>{formatVnd(stay.totalPrice)}</td>
                  <td>{formatVnd(stay.totalFee || 0)}</td>
                  <td>{stay.rescheduleCount || 0}</td>
                  <td>
                    {stay.status === "COMPLETED"
                      ? `${formatVnd(stay.discount)} / ${formatVnd(stay.finalAmount)}`
                      : "-"}
                  </td>
                  <td>
                    <span className={`badge ${stay.status.toLowerCase()}`}>{stay.status}</span>
                  </td>
                  <td className="actions-cell">
                    {stay.status === "BOOKED" && (
                      <>
                        <button
                          type="button"
                          className="secondary small-btn"
                          onClick={() => {
                            setRescheduleTarget(stay);
                            setNewDate(stay.checkInDate);
                            setCompleteTarget(null);
                          }}
                        >
                          Đổi lịch
                        </button>
                        <button
                          type="button"
                          className="small-btn"
                          onClick={() => {
                            setCompleteTarget(stay);
                            setLoyaltyCode("");
                            setRescheduleTarget(null);
                          }}
                        >
                          Hoàn tất
                        </button>
                        <button
                          type="button"
                          className="secondary small-btn"
                          onClick={() => handleCancelStay(stay)}
                        >
                          Huỷ
                        </button>
                      </>
                    )}
                    <button
                      type="button"
                      className="secondary small-btn"
                      onClick={() => handleViewHistory(stay)}
                    >
                      Lịch sử
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Báo cáo công suất và doanh thu theo ngày</h3>
        <div className="filter-row">
          <input type="date" value={reportDate} onChange={(e) => setReportDate(e.target.value)} />
          <button type="button" onClick={handleViewReport}>
            Xem báo cáo
          </button>
        </div>

        {report && (
          <div className="report-grid">
            <div className="report-box">
              <h4>Công suất chuồng BOOKED ({report.date})</h4>
              <p>
                <strong>SMALL:</strong> {report.smallCapacity.used}/{report.smallCapacity.total} đã dùng
                (còn trống {report.smallCapacity.remaining})
              </p>
              <p>
                <strong>LARGE:</strong> {report.largeCapacity.used}/{report.largeCapacity.total} đã dùng
                (còn trống {report.largeCapacity.remaining})
              </p>
            </div>
            <div className="report-box">
              <h4>Doanh thu đơn COMPLETED ({report.date})</h4>
              <p>
                <strong>Số đơn hoàn tất:</strong> {report.completedCount}
              </p>
              <p>
                <strong>Doanh thu gốc:</strong> {formatVnd(report.totalOriginalPrice)}
              </p>
              <p>
                <strong>Tổng phí đổi lịch:</strong> {formatVnd(report.totalRescheduleFee)}
              </p>
              <p>
                <strong>Tổng giảm giá:</strong> {formatVnd(report.totalDiscount)}
              </p>
              <p>
                <strong>Doanh thu thực thu:</strong> {formatVnd(report.totalFinalAmount)}
              </p>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
