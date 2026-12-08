/**
 * File Name   : OfficialRoutes
 * Description : official 도메인 라우트 정의
 */
import { lazy } from "react";
import { Navigate, type RouteObject } from "react-router-dom";
import MainLayout from "../layouts/shared/MainLayout";
import SubmenuLayout from "../layouts/site/SubmenuLayout";
import ProtectedRoute from "./ProtectedRoute";
import { OfficialArticleWrite } from "../official/officialPermission";

const OfficialIndexPage = lazy(
  () => import("../official/index/officialIndexPage"),
);
const PastorPage = lazy(() => import("../official/about/pastor/pastorPage"));
const PeoplePageView = lazy(
  () => import("../official/about/people/peoplePageView"),
);
const HistoryPageView = lazy(
  () => import("../official/about/history/historyPageView"),
);
const HistoryPageWrite = lazy(
  () => import("../official/about/history/historyPageWrite"),
);
const CellGroupPageView = lazy(
  () => import("../official/training/cellgroup/cellGroupPageView"),
);
const CoursePage = lazy(() => import("../official/training/course/coursePage"));
const ServiceGroupPageView = lazy(
  () => import("../official/training/servicegroup/serviceGroupPageView"),
);
const WorshipTimeView = lazy(
  () => import("../official/worship/time/worshipTimeView"),
);
const WorshipTimeWrite = lazy(
  () => import("../official/worship/time/worshipTimeWrite"),
);
const LivePage = lazy(() => import("../official/worship/live/livePage"));
const SermonsList = lazy(
  () => import("../official/worship/sermons/sermonsList"),
);
const SermonsView = lazy(
  () => import("../official/worship/sermons/sermonsView"),
);
const SermonsWrite = lazy(
  () => import("../official/worship/sermons/sermonsWrite"),
);
const SchoolPage = lazy(() => import("../official/nextgen/school/schoolPage"));
const SchoolView = lazy(() => import("../official/nextgen/school/schoolView"));
const SchoolWrite = lazy(
  () => import("../official/nextgen/school/schoolWrite"),
);
const YouthPage = lazy(() => import("../official/nextgen/youth/youthPage"));
const YouthView = lazy(() => import("../official/nextgen/youth/youthView"));
const YouthWrite = lazy(() => import("../official/nextgen/youth/youthWrite"));

const NoticeList = lazy(() => import("../official/news/notice/noticeList"));
const NoticeView = lazy(() => import("../official/news/notice/noticeView"));
const NoticeWrite = lazy(() => import("../official/news/notice/noticeWrite"));

const GalleryList = lazy(() => import("../official/news/gallery/galleryList"));
const GalleryView = lazy(() => import("../official/news/gallery/galleryView"));
const GalleryWrite = lazy(
  () => import("../official/news/gallery/galleryWrite"),
);

const BulletinList = lazy(
  () => import("../official/news/bulletin/bulletinList"),
);
const BulletinView = lazy(
  () => import("../official/news/bulletin/bulletinView"),
);
const BulletinWrite = lazy(
  () => import("../official/news/bulletin/bulletinWrite"),
);
const MemberList = lazy(() => import("../official/news/member/memberList"));
const MemberView = lazy(() => import("../official/news/member/memberView"));
const MemberWrite = lazy(() => import("../official/news/member/memberWrite"));

// ★ 배너 관리 (List/View/Write 분리)
const BannerList = lazy(() => import("../official/news/banner/bannerList"));
const BannerView = lazy(() => import("../official/news/banner/bannerView"));
const BannerWrite = lazy(() => import("../official/news/banner/bannerWrite"));

const OutreachPage = lazy(
  () => import("../official/training/outreach/outreachPage"),
);
const MissionPage = lazy(() => import("../official/news/mission/missionPage"));
const MissionView = lazy(() => import("../official/news/mission/missionView"));
const MissionWrite = lazy(
  () => import("../official/news/mission/missionWrite"),
);
const NextstepsPage = lazy(
  () => import("../official/news/nextsteps/nextstepsPage"),
);
const EventCalendarPage = lazy(
  () => import("../official/news/eventcalendar/eventcalendarPage"),
);
const LocationPage = lazy(
  () => import("../official/about/location/locationPage"),
);
const ContributionPage = lazy(
  () => import("../official/about/contribution/contributionPage"),
);

export const officialRoutes: RouteObject[] = [
  {
    path: "/",
    element: <MainLayout />,
    children: [
      { index: true, element: <OfficialIndexPage /> },
      { path: "official", element: <Navigate to="/" replace /> },
      {
        path: "about",
        element: <SubmenuLayout />,
        children: [
          { path: "pastor", element: <PastorPage /> },
          { path: "people", element: <PeoplePageView /> },
          { path: "history", element: <HistoryPageView /> },
          // 등록/수정 화면은 로그인 세션이 있어야 열린다(서버도 변경 요청에 인증을 요구한다).
          { path: "history/write", element: <ProtectedRoute><HistoryPageWrite /></ProtectedRoute> },
          { path: "location", element: <LocationPage /> },
          { path: "contribution", element: <ContributionPage /> },
        ],
      },
      {
        path: "worship",
        element: <SubmenuLayout />,
        children: [
          { path: "time", element: <WorshipTimeView /> },
          { path: "time/write", element: <ProtectedRoute><WorshipTimeWrite /></ProtectedRoute> },
          { path: "live", element: <LivePage /> },
          { path: "sermons", element: <SermonsList /> },
          { path: "sermons/view", element: <SermonsView /> },
          { path: "sermons/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_SERMONS"><SermonsWrite /></OfficialArticleWrite></ProtectedRoute> },
        ],
      },
      {
        path: "training",
        element: <SubmenuLayout />,
        children: [
          { path: "cellgroup", element: <CellGroupPageView /> },
          { path: "course", element: <CoursePage /> },
          { path: "servicegroup", element: <ServiceGroupPageView /> },
          { path: "outreach", element: <OutreachPage /> },
        ],
      },
      {
        path: "nextgen",
        element: <SubmenuLayout />,
        children: [
          {
            path: "school",
            element: <SchoolPage />,
          },
          { path: "school/view", element: <SchoolView /> },
          { path: "school/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_SCHOOL"><SchoolWrite /></OfficialArticleWrite></ProtectedRoute> },
          {
            path: "youth",
            element: <YouthPage />,
          },
          { path: "youth/view", element: <YouthView /> },
          { path: "youth/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_YOUTH"><YouthWrite /></OfficialArticleWrite></ProtectedRoute> },
        ],
      },
      {
        path: "news",
        element: <SubmenuLayout />,
        children: [
          { path: "notice", element: <NoticeList /> },
          { path: "notice/view", element: <NoticeView /> },
          { path: "notice/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_NOTICE"><NoticeWrite /></OfficialArticleWrite></ProtectedRoute> },
          { path: "gallery", element: <GalleryList /> },
          { path: "gallery/view", element: <GalleryView /> },
          { path: "gallery/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_GALLERY"><GalleryWrite /></OfficialArticleWrite></ProtectedRoute> },
          { path: "bulletin", element: <BulletinList /> },
          { path: "bulletin/view", element: <BulletinView /> },
          { path: "bulletin/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_BULLETIN"><BulletinWrite /></OfficialArticleWrite></ProtectedRoute> },
          { path: "member", element: <MemberList /> },
          { path: "member/view", element: <MemberView /> },
          { path: "member/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_MEMBER"><MemberWrite /></OfficialArticleWrite></ProtectedRoute> },
          // ★ 배너 관리
          { path: "banner", element: <BannerList /> },
          { path: "banner/view", element: <BannerView /> },
          { path: "banner/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_BANNER"><BannerWrite /></OfficialArticleWrite></ProtectedRoute> },
          { path: "mission", element: <MissionPage /> },
          { path: "mission/view", element: <MissionView /> },
          { path: "mission/write", element: <ProtectedRoute><OfficialArticleWrite programId="PROGRAM_MISSION"><MissionWrite /></OfficialArticleWrite></ProtectedRoute> },
          { path: "nextsteps", element: <NextstepsPage /> },
          { path: "eventcalendar", element: <EventCalendarPage /> },
        ],
      },
    ],
  },
];
