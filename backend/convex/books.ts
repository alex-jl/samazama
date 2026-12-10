import { ConvexError, v } from "convex/values";
import { paginationOptsValidator } from "convex/server";
import { mutation, query, type MutationCtx, type QueryCtx } from "./_generated/server";
import type { Doc, Id } from "./_generated/dataModel";
import { eventSource, progressUnit, shelf, type Progress } from "./schema";
import { requireUserId } from "./users";

type Source = Doc<"readingEvents">["source"];

function requireCount(name: string, value: number) {
  if (!Number.isInteger(value) || value < 0) {
    throw new ConvexError(`${name} must be a non-negative integer`);
  }
}

async function findBook(ctx: QueryCtx, userId: Id<"users">, bookmeterId: number) {
  return ctx.db
    .query("books")
    .withIndex("by_user_and_bookmeter_id", (q) =>
      q.eq("userId", userId).eq("bookmeterId", bookmeterId),
    )
    .unique();
}

async function findOrTrackBook(
  ctx: MutationCtx,
  userId: Id<"users">,
  bookmeterId: number,
  source: Source,
) {
  const existing = await findBook(ctx, userId, bookmeterId);
  if (existing !== null) return existing;
  const now = Date.now();
  const bookId = await ctx.db.insert("books", {
    userId,
    bookmeterId,
    trackedAt: now,
    lastReadAt: now,
  });
  await ctx.db.insert("readingEvents", { userId, bookId, bookmeterId, source, kind: "tracked" });
  return (await ctx.db.get(bookId))!;
}

function bookView(book: Doc<"books">) {
  return {
    bookmeterId: book.bookmeterId,
    trackedAt: book.trackedAt,
    lastReadAt: book.lastReadAt,
    shelf: book.shelf ?? null,
    progress: book.progress ?? null,
  };
}

const MAX_ALIASES = 50;

async function replaceAliases(
  ctx: MutationCtx,
  book: Doc<"books">,
  aliasBookmeterIds: number[],
) {
  if (aliasBookmeterIds.length > MAX_ALIASES) {
    throw new ConvexError(`A book can have at most ${MAX_ALIASES} aliases`);
  }
  const existing = await ctx.db
    .query("bookAliases")
    .withIndex("by_book", (q) => q.eq("bookId", book._id))
    .collect();
  const wanted = new Set(aliasBookmeterIds.filter((id) => id !== book.bookmeterId));
  for (const alias of existing) {
    if (!wanted.delete(alias.aliasBookmeterId)) await ctx.db.delete(alias._id);
  }
  for (const aliasBookmeterId of wanted) {
    await ctx.db.insert("bookAliases", { userId: book.userId, bookId: book._id, aliasBookmeterId });
  }
}

export const setShelf = mutation({
  args: {
    bookmeterId: v.number(),
    source: eventSource,
    shelf: v.union(shelf, v.null()),
    aliasBookmeterIds: v.optional(v.array(v.number())),
  },
  handler: async (ctx, { bookmeterId, source, shelf, aliasBookmeterIds }) => {
    const userId = await requireUserId(ctx);
    const book = await findOrTrackBook(ctx, userId, bookmeterId, source);
    if (aliasBookmeterIds !== undefined) await replaceAliases(ctx, book, aliasBookmeterIds);
    const previousShelf = book.shelf ?? null;
    if (previousShelf === shelf) return null;
    await ctx.db.patch(book._id, { shelf: shelf ?? undefined });
    await ctx.db.insert("readingEvents", {
      userId,
      bookId: book._id,
      bookmeterId,
      source,
      kind: "shelved",
      shelf,
      previousShelf,
    });
    return null;
  },
});

export const recordProgress = mutation({
  args: {
    bookmeterId: v.number(),
    source: eventSource,
    unit: progressUnit,
    read: v.number(),
    total: v.number(),
  },
  handler: async (ctx, { bookmeterId, source, unit, read, total }) => {
    const userId = await requireUserId(ctx);
    requireCount("read", read);
    requireCount("total", total);
    if (total === 0) {
      throw new ConvexError("total must be more than 0");
    }
    if (read > total) {
      throw new ConvexError(`read is more than the book's ${total} ${unit}`);
    }
    const book = await findOrTrackBook(ctx, userId, bookmeterId, source);
    const previous = book.progress;
    if (previous?.unit === unit && previous.read === read && previous.total === total) {
      return null;
    }
    const progress: Progress = { unit, read, total, fraction: read / total };
    await ctx.db.patch(book._id, { progress, lastReadAt: Date.now() });
    await ctx.db.insert("readingEvents", {
      userId,
      bookId: book._id,
      bookmeterId,
      source,
      kind: "progress",
      progress,
      fractionDelta: progress.fraction - (previous?.fraction ?? 0),
    });
    return null;
  },
});

export const get = query({
  args: { bookmeterId: v.number() },
  handler: async (ctx, { bookmeterId }) => {
    const userId = await requireUserId(ctx);
    const book = await findBook(ctx, userId, bookmeterId);
    return book === null ? null : bookView(book);
  },
});

const MAX_BOOKS_BY_IDS = 100;

export const byIds = query({
  args: { bookmeterIds: v.array(v.number()) },
  handler: async (ctx, { bookmeterIds }) => {
    const userId = await requireUserId(ctx);
    if (bookmeterIds.length > MAX_BOOKS_BY_IDS) {
      throw new ConvexError(`At most ${MAX_BOOKS_BY_IDS} books can be read at once`);
    }
    const found = await Promise.all(
      [...new Set(bookmeterIds)].map(async (bookmeterId) => {
        const book = await findBook(ctx, userId, bookmeterId);
        if (book !== null) return { ...bookView(book), aliasOf: null };
        const aliases = await ctx.db
          .query("bookAliases")
          .withIndex("by_user_and_alias", (q) =>
            q.eq("userId", userId).eq("aliasBookmeterId", bookmeterId),
          )
          .take(MAX_ALIASES);
        const aliasedBooks = (await Promise.all(aliases.map((alias) => ctx.db.get(alias.bookId))))
          .filter((aliased) => aliased !== null);
        const aliased = aliasedBooks.find((b) => b.shelf !== undefined) ?? aliasedBooks[0];
        if (aliased === undefined) return null;
        // The alias is reported under the id that was asked for.
        return { ...bookView(aliased), bookmeterId, aliasOf: aliased.bookmeterId };
      }),
    );
    return found.filter((book) => book !== null);
  },
});

export const list = query({
  args: {},
  handler: async (ctx) => {
    const userId = await requireUserId(ctx);
    const books = await ctx.db
      .query("books")
      .withIndex("by_user_and_bookmeter_id", (q) => q.eq("userId", userId))
      .collect();
    return books.map(bookView);
  },
});

export const recent = query({
  args: { limit: v.number() },
  handler: async (ctx, { limit }) => {
    const userId = await requireUserId(ctx);
    const books = await ctx.db
      .query("books")
      .withIndex("by_user_and_last_read", (q) => q.eq("userId", userId))
      .order("desc")
      .filter((q) =>
        q.and(
          q.neq(q.field("shelf"), "completed"),
          q.neq(q.field("progress"), undefined),
        ),
      )
      .take(limit);
    return books.map(bookView);
  },
});

export const feed = query({
  args: { paginationOpts: paginationOptsValidator },
  handler: async (ctx, { paginationOpts }) => {
    const userId = await requireUserId(ctx);
    return ctx.db
      .query("readingEvents")
      .withIndex("by_user", (q) => q.eq("userId", userId))
      .order("desc")
      .paginate(paginationOpts);
  },
});

export const bookFeed = query({
  args: { bookmeterId: v.number(), paginationOpts: paginationOptsValidator },
  handler: async (ctx, { bookmeterId, paginationOpts }) => {
    const userId = await requireUserId(ctx);
    const book = await findBook(ctx, userId, bookmeterId);
    if (book === null) {
      return { page: [], isDone: true, continueCursor: "" };
    }
    return ctx.db
      .query("readingEvents")
      .withIndex("by_book", (q) => q.eq("bookId", book._id))
      .order("desc")
      .paginate(paginationOpts);
  },
});
