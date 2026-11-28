import { createRoot } from "react-dom/client";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { ArticleWrite } from "../src/common/article/ArticleWrite";

createRoot(document.getElementById("root")!).render(
  <MemoryRouter>
    <Routes>
      <Route path="/" element={<ArticleWrite templateCode="MEMBER_NEWS" basePath="/done" />} />
      <Route path="/done" element={<p>Done</p>} />
    </Routes>
  </MemoryRouter>,
);
