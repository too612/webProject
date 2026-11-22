import { createRoot } from "react-dom/client";
import { MemoryRouter } from "react-router-dom";
import { useAuthStore } from "../src/common/auth/authStore";
import HistoryPageWrite from "../src/official/about/history/historyPageWrite";

useAuthStore.getState().setAuth({
  userId: "test",
  permissions: {
    PROGRAM_HOME: { programId: "PROGRAM_HOME", canRead: true, canUpdate: true, canDelete: true },
  },
});

createRoot(document.getElementById("root")!).render(
  <MemoryRouter initialEntries={["/about/history/write"]}>
    <HistoryPageWrite />
  </MemoryRouter>,
);
