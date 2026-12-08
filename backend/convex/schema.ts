import { defineSchema, defineTable } from "convex/server";
import { v } from "convex/values";

export default defineSchema({
  users: defineTable({}),

  books: defineTable({
    userId: v.id("users"),
    bookmeterId: v.number(),
    totalPages: v.number(),
    totalCharacters: v.number(),
    pagesRead: v.number(),
    charactersRead: v.number(),
  }).index("by_user_and_bookmeter_id", ["userId", "bookmeterId"]),

  readingUpdates: defineTable({
    userId: v.id("users"),
    bookId: v.id("books"),
    bookmeterId: v.number(),
    pagesRead: v.number(),
    charactersRead: v.number(),
    pagesDelta: v.number(),
    charactersDelta: v.number(),
  })
    .index("by_user", ["userId"])
    .index("by_book", ["bookId"]),
});
