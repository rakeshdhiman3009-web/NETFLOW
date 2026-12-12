import React, { useState, useEffect, useRef } from "react";
import { useOutletContext } from "react-router-dom";
import { Download, Plus, Pencil, Trash2, X } from "../components/Icons";
import { exportCSV } from "../services/storage";
import { Card, Header, Button, SearchBox, Status, FormField, Input, Select } from "../components/UI";
import { validateRequired, validateEmail, validatePassword } from "../services/validation";
import { netflowApi, normalizeRole } from "../services/api";

export default function Users({ query = "" }) {
  const outletCtx = useOutletContext();
  const globalQuery = outletCtx?.query ?? query;

  const [rows, setRows] = useState([]);
  useEffect(() => { netflowApi.users().then(data => setRows(data.map(u => ({...u, role: normalizeRole(u.role), status: u.active ? "Active" : "Inactive"})))).catch(() => {}); }, []);
  const [q, setQ] = useState(globalQuery);
  const [edit, setEdit] = useState(null);
  const [errors, setErrors] = useState({});
  const [touched, setTouched] = useState({});

  const nameInputRef = useRef(null);

  const [f, setF] = useState({
    name: "",
    email: "",
    role: "Student",
    status: "Active",
    password: "",
  });

  // Sync global search from topbar
  useEffect(() => {
    if (globalQuery !== undefined) {
      setQ(globalQuery);
    }
  }, [globalQuery]);

  // Focus first input on modal open (DOM manipulation via ref)
  useEffect(() => {
    if (edit) {
      setTimeout(() => nameInputRef.current?.focus(), 100);
    }
  }, [edit]);

  const list = rows.filter((x) =>
    Object.values(x).join(" ").toLowerCase().includes(q.toLowerCase())
  );

  const validate = () => {
    const errs = {};
    const nameErr = validateRequired(f.name, "Full Name");
    if (nameErr) errs.name = nameErr;

    const emailErr = validateEmail(f.email);
    if (emailErr) errs.email = emailErr;

    if (edit?.new) {
      const passwordErr = validatePassword(f.password, 6);
      if (passwordErr) errs.password = passwordErr;
    }
    setErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleBlur = (field) => {
    setTouched((prev) => ({ ...prev, [field]: true }));
    validate();
  };

  async function save(e) {
    e.preventDefault();
    setTouched({ name: true, email: true, password: Boolean(edit?.new) });
    if (!validate()) return;

    try {
      if (edit && !edit.new) {
        const updated = await netflowApi.updateUser(edit.id, { name: f.name, role: f.role.toUpperCase() === "ADMINISTRATOR" ? "ADMIN" : f.role.toUpperCase(), active: f.status === "Active" });
        setRows(prev => prev.map(x => x.id === edit.id ? {...updated, role: normalizeRole(updated.role), status: updated.active ? "Active" : "Inactive"} : x));
      } else {
        const created = await netflowApi.addUser({
          name: f.name.trim(),
          email: f.email.trim(),
          role: f.role.toUpperCase() === "ADMINISTRATOR" ? "ADMIN" : f.role.toUpperCase(),
          password: f.password,
        });
        setRows(prev => [...prev, {...created, role: normalizeRole(created.role), status: created.active ? "Active" : "Inactive"}]);
      }
    } catch (error) { alert(error.message); return; }
    setEdit(null);
    setErrors({});
    setTouched({});
  }

  return (
    <Card>
      <Header
        title="User Management"
        subtitle={`${rows.length} registered users`}
        action={
          <div className="actions">
            <Button
              variant="ghost"
              icon={<Download size={15} />}
              onClick={() => exportCSV("netflow-users.csv", list)}
            >
              Export CSV
            </Button>
            <Button
              icon={<Plus size={15} />}
              onClick={() => {
                setF({
                  name: "",
                  email: "",
                  role: "Student",
                  status: "Active",
                  password: "",
                });
                setEdit({ new: true });
                setErrors({});
                setTouched({});
              }}
            >
              Add User
            </Button>
          </div>
        }
      />
      <SearchBox value={q} onChange={setQ} placeholder="Search users by name, email, or role..." />
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>User</th>
              <th>Email</th>
              <th>Role</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {list.map((u) => (
              <tr key={u.id}>
                <td>
                  <div className="user-cell">
                    <div className="table-avatar">
                      {u.name
                        .split(" ")
                        .map((x) => x[0])
                        .slice(0, 2)
                        .join("")}
                    </div>
                    <div>
                      <b>{u.name}</b>
                      <small>{u.id}</small>
                    </div>
                  </div>
                </td>
                <td>{u.email}</td>
                <td>
                  <span className="role">{u.role}</span>
                </td>
                <td>
                  <Status value={u.status} />
                </td>
                <td>
                  <button
                    className="icon-btn sm"
                    onClick={() => {
                      setEdit(u);
                      setF({ ...u, password: "" });
                      setErrors({});
                      setTouched({});
                    }}
                    aria-label="Edit user"
                    title="Edit user"
                  >
                    <Pencil size={14} />
                  </button>
                  <button
                    className="icon-btn sm"
                    onClick={() => {
                      if (confirm("Delete this user?")) {
                        netflowApi.deleteUser(u.id).then(() => setRows(prev => prev.filter(x => x.id !== u.id))).catch(error => alert(error.message));
                      }
                    }}
                    aria-label="Delete user"
                    title="Delete user"
                  >
                    <Trash2 size={14} />
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {edit && (
        <div className="modal-bg" role="dialog" aria-modal="true">
          <form className="modal" onSubmit={save}>
            <div className="modal-head">
              <h2>{edit.new ? "Create user account" : "Edit user"}</h2>
              <button
                type="button"
                className="icon-btn"
                onClick={() => setEdit(null)}
                aria-label="Close modal"
              >
                <X size={17} />
              </button>
            </div>

            <Input
              inputRef={nameInputRef}
              id="user-name"
              label="Full Name"
              required
              value={f.name}
              onChange={(val) => setF({ ...f, name: String(val) })}
              onBlur={() => handleBlur("name")}
              error={errors.name}
              touched={touched.name}
              placeholder="e.g. Priya Sharma"
            />

            <Input
              id="user-email"
              label="Email Address"
              type="email"
              required
              value={f.email}
              onChange={(val) => setF({ ...f, email: String(val) })}
              onBlur={() => handleBlur("email")}
              error={errors.email}
              touched={touched.email}
              placeholder="name@college.edu"
            />

            {edit.new && (
              <Input
                id="user-password"
                label="Initial Password"
                type="password"
                required
                value={f.password}
                onChange={(val) => setF({ ...f, password: String(val) })}
                onBlur={() => handleBlur("password")}
                error={errors.password}
                touched={touched.password}
                placeholder="At least 6 characters"
              />
            )}

            <div className="two-col">
              <Select
                id="user-role"
                label="Role"
                value={f.role}
                onChange={(e) => setF({ ...f, role: e.target.value })}
                options={["Student", "Faculty", "Administrator"]}
              />

              <Select
                id="user-status"
                label="Status"
                value={f.status}
                onChange={(e) => setF({ ...f, status: e.target.value })}
                options={["Active", "Inactive"]}
              />
            </div>

            <div className="modal-actions">
              <Button
                type="button"
                variant="ghost"
                onClick={() => setEdit(null)}
              >
                Cancel
              </Button>
              <Button type="submit">{edit.new ? "Create Account" : "Save User"}</Button>
            </div>
          </form>
        </div>
      )}
    </Card>
  );
}

export { Users, Users as UsersPage };
