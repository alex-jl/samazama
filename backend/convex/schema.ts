import { defineSchema, defineTable } from "convex/server";
import { v, type Infer } from "convex/values";

export const progressUnit = v.union(v.literal("pages"), v.literal("characters"));

export const eventSource = v.union(v.literal("samazama"), v.literal("hoshi"));

export const shelf = v.union(
  v.literal("wish"),
  v.literal("owned"),
  v.literal("reading"),
  v.literal("completed"),
);

export type Shelf = Infer<typeof shelf>;

// Progress is kept in the unit it was reported in. Pages and characters are only ever
// compared through the fraction, so neither is derived from the other.
export const progress = v.object({
  unit: progressUnit,
  read: v.number(),
  total: v.number(),
  fraction: v.number(),
});

export type Progress = Infer<typeof progress>;

const eventFields = {
  userId: v.id("users"),
  bookId: v.id("books"),
  bookmeterId: v.number(),
  source: eventSource,
};

export default defineSchema({
  users: defineTable({}),

  books: defineTable({
    userId: v.id("users"),
    bookmeterId: v.number(),
    trackedAt: v.number(),
    lastReadAt: v.number(),
    shelf: v.optional(shelf),
    progress: v.optional(progress),
  })
    .index("by_user_and_bookmeter_id", ["userId", "bookmeterId"])
    .index("by_user_and_last_read", ["userId", "lastReadAt"]),

  // Other editions of a tracked book, so a different format can show the book's shelf.
  bookAliases: defineTable({
    userId: v.id("users"),
    bookId: v.id("books"),
    aliasBookmeterId: v.number(),
  })
    .index("by_user_and_alias", ["userId", "aliasBookmeterId"])
    .index("by_book", ["bookId"]),

  readingEvents: defineTable(
    v.union(
      v.object({ ...eventFields, kind: v.literal("tracked") }),
      v.object({
        ...eventFields,
        kind: v.literal("progress"),
        progress,
        fractionDelta: v.number(),
      }),
      v.object({
        ...eventFields,
        kind: v.literal("shelved"),
        shelf: v.union(shelf, v.null()),
        previousShelf: v.union(shelf, v.null()),
      }),
    ),
  )
    .index("by_user", ["userId"])
    .index("by_book", ["bookId"]),
});
