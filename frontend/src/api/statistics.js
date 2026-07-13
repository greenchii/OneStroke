import { homeData } from '../mock/home'
import { notebookPages } from '../mock/practice'

export async function getOverview() {
  return homeData.overview
}

export async function getRecentRecords() {
  return notebookPages
}
