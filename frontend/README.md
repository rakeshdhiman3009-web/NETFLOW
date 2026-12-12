# NetFlow React frontend

Requirements: Node.js 18+ and npm.

```powershell
npm install
npm run dev
```

Open `http://localhost:5173`. The frontend calls the Java backend at `http://localhost:8080/api`. Copy `.env.example` to `.env` to override `VITE_API_URL`.

To create a production bundle: `npm run build`.
