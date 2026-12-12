import React, { useState, useEffect } from "react";
import { useOutletContext } from "react-router-dom";
import { Plus, CalendarDays, Clock3, MapPin } from "../components/Icons";

import { netflowApi } from "../services/api";
import { Card, Header, Button, Status, SearchBox } from "../components/UI";
import { useCartStore } from "../store/useCartStore";
import { useAuth } from "../contexts/AuthContext";
import BookingCartModal from "../components/BookingCartModal";

export default function Bookings({ query = "" }) {
  const outletCtx = useOutletContext();
  const globalQuery = outletCtx?.query ?? query;

  const { openCart, receipt } = useCartStore();
  const { currentUser } = useAuth();
  const canApprove = currentUser?.role === "Administrator" || currentUser?.role === "Faculty";

  // Bookings come from the database (GET /api/bookings); nothing is shown from the browser cache.
  const [rows, setRows] = useState([]);

  const [q, setQ] = useState(globalQuery);
  useEffect(() => { netflowApi.bookings().then((data) => setRows(data.map((b) => ({ ...b, status: String(b.status).toLowerCase().replace(/^\w/, c => c.toUpperCase()), date: b.date, time: b.time || b.slot })))) .catch(() => {}); }, [receipt]);

  // Sync global search from
  useEffect(() => {
    if (globalQuery !== undefined) {
      setQ(globalQuery);
    }
  }, [globalQuery]);


  async function approve(id) { try { await netflowApi.decideBooking(id, true); const data = await netflowApi.bookings(); setRows(data.map(b => ({...b,status:String(b.status).toLowerCase().replace(/^\w/,c=>c.toUpperCase()),time:b.time||b.slot}))); } catch(e) { alert(e.message); } }

  async function cancelBooking(id) { try { await netflowApi.cancelBooking(id); const data = await netflowApi.bookings(); setRows(data.map(b => ({...b,status:String(b.status).toLowerCase().replace(/^\w/,c=>c.toUpperCase()),time:b.time||b.slot}))); } catch(e) { alert(e.message); } }

  const list = rows.filter((b) =>
    Object.values(b).join(" ").toLowerCase().includes(q.toLowerCase())
  );

  return (
    <>
      <Card>
        <Header
          title="Resource Bookings"
          subtitle={`${rows.length} booking requests • Managed via Zustand Requisition Cart`}
          action={
            <Button
              icon={<Plus size={15} />}
              onClick={openCart}
              title="Open Booking Requisition Cart"
            >
              New Booking
            </Button>
          }
        />

        <SearchBox
          value={q}
          onChange={setQ}
          placeholder="Search bookings by resource, user, date, or status..."
        />

        <div className="booking-list">
          {list.length === 0 ? (
            <div
              style={{
                textAlign: "center",
                padding: "30px",
                color: "var(--muted)",
                fontSize: "12px",
              }}
            >
              No bookings matching your search query.
            </div>
          ) : (
            list.map((b) => (
              <div className="booking" key={b.id}>
                <div className="date">
                  <CalendarDays size={17} />
                  <b>{b.date}</b>
                </div>
                <div>
                  <b>{b.resource}</b>
                  <small>
                    {b.user} {b.receiptId ? `• ${b.receiptId}` : ""}
                  </small>
                </div>
                <div className="booking-time">
                  <span>
                    <Clock3 size={13} />
                    {b.time}
                  </span>
                  <span>
                    <MapPin size={13} />
                    Campus
                  </span>
                </div>
                <Status value={b.status} />
                <div style={{ display: "flex", gap: "6px" }}>
                  {b.status === "Pending" && canApprove && (
                    <Button variant="ghost" onClick={() => approve(b.id)}>
                      Approve
                    </Button>
                  )}
                  {b.status !== "Cancelled" && (
                    <Button
                      variant="ghost"
                      onClick={() => cancelBooking(b.id)}
                      style={{ color: "var(--danger)", fontSize: "10px" }}
                    >
                      Cancel
                    </Button>
                  )}
                </div>
              </div>
            ))
          )}
        </div>
      </Card>

      {/* Global Booking Cart & Checkout Modal */}
      <BookingCartModal />
    </>
  );
}

export { Bookings };