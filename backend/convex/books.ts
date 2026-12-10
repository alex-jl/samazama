import { ConvexError, v } from "convex/values";
import { paginationOptsValidator } from "convex/server";
import { mutation, query, type QueryCtx } from "./_generated/server";
import type { Id } from "./_generated/dataModel";
import { requireUserId } from "./users";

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

async function requireBook(ctx: QueryCtx, userId: Id<"users">, bookmeterId: number) {
  const book = await findBook(ctx, userId, bookmeterId);
  if (book === null) {
    throw new ConvexError(`Book ${bookmeterId} is not tracked`);
  }
  return book;
}

export const track = mutation({
  args: {
    bookmeterId: v.number(),
    totalPages: v.number(),
    totalCharacters: v.number(),
  },
  handler: async (ctx, { bookmeterId, totalPages, totalCharacters }) => {
    const userId = await requireUserId(ctx);
    requireCount("totalPages", totalPages);
    requireCount("totalCharacters", totalCharacters);
    const existing = await findBook(ctx, userId, bookmeterId);
    if (existing !== null) {
      await ctx.db.patch(existing._id, { totalPages, totalCharacters });
      return existing._id;
    }
    return ctx.db.insert("books", {
      userId,
      bookmeterId,
      totalPages,
      totalCharacters,
      pagesRead: 0,
      charactersRead: 0,
    });
  },
});

export const list = query({
  args: {},
  handler: async (ctx) => {
    const userId = await requireUserId(ctx);
    return ctx.db
      .query("books")
      .withIndex("by_user_and_bookmeter_id", (q) => q.eq("userId", userId))
      .collect();
  },
});

export const get = query({
  args: { bookmeterId: v.number() },
  handler: async (ctx, { bookmeterId }) => {
    const userId = await requireUserId(ctx);
    return findBook(ctx, userId, bookmeterId);
  },
});

export const updateProgress = mutation({
  args: {
    bookmeterId: v.number(),
    pagesRead: v.optional(v.number()),
    charactersRead: v.optional(v.number()),
  },
  handler: async (ctx, args) => {
    const userId = await requireUserId(ctx);
    const book = await requireBook(ctx, userId, args.bookmeterId);
    const pagesRead = args.pagesRead ?? book.pagesRead;
    const charactersRead = args.charactersRead ?? book.charactersRead;
    requireCount("pagesRead", pagesRead);
    requireCount("charactersRead", charactersRead);
    if (pagesRead > book.totalPages) {
      throw new ConvexError(`pagesRead is more than the book's ${book.totalPages} pages`);
    }
    if (charactersRead > book.totalCharacters) {
      throw new ConvexError(
        `charactersRead is more than the book's ${book.totalCharacters} characters`,
      );
    }
    const pagesDelta = pagesRead - book.pagesRead;
    const charactersDelta = charactersRead - book.charactersRead;
    if (pagesDelta === 0 && charactersDelta === 0) {
      return null;
    }
    await ctx.db.patch(book._id, { pagesRead, charactersRead });
    return ctx.db.insert("readingUpdates", {
      userId,
      bookId: book._id,
      bookmeterId: book.bookmeterId,
      pagesRead,
      charactersRead,
      pagesDelta,
      charactersDelta,
    });
  },
});

export const setPagesRead = mutation({
  args: {
    bookmeterId: v.number(),
    pagesRead: v.number(),
    totalPages: v.number(),
  },
  handler: async (ctx, { bookmeterId, pagesRead, totalPages }) => {
    const userId = await requireUserId(ctx);
    requireCount("pagesRead", pagesRead);
    requireCount("totalPages", totalPages);
    if (pagesRead > totalPages) {
      throw new ConvexError(`pagesRead is more than the book's ${totalPages} pages`);
    }
    let book = await findBook(ctx, userId, bookmeterId);
    if (book === null) {
      const bookId = await ctx.db.insert("books", {
        userId,
        bookmeterId,
        totalPages,
        totalCharacters: 0,
        pagesRead: 0,
        charactersRead: 0,
      });
      book = (await ctx.db.get(bookId))!;
    } else if (book.totalPages !== totalPages) {
      await ctx.db.patch(book._id, { totalPages });
    }
    const pagesDelta = pagesRead - book.pagesRead;
    if (pagesDelta !== 0) {
      await ctx.db.patch(book._id, { pagesRead });
      await ctx.db.insert("readingUpdates", {
        userId,
        bookId: book._id,
        bookmeterId,
        pagesRead,
        charactersRead: book.charactersRead,
        pagesDelta,
        charactersDelta: 0,
      });
    }
    return pagesRead;
  },
});

export const setCharactersRead = mutation({
  args: {
    bookmeterId: v.number(),
    charactersRead: v.number(),
    totalCharacters: v.number(),
  },
  handler: async (ctx, { bookmeterId, charactersRead, totalCharacters }) => {
    const userId = await requireUserId(ctx);
    requireCount("charactersRead", charactersRead);
    requireCount("totalCharacters", totalCharacters);
    if (charactersRead > totalCharacters) {
      throw new ConvexError(`charactersRead is more than the book's ${totalCharacters} characters`);
    }
    let book = await findBook(ctx, userId, bookmeterId);
    if (book === null) {
      const bookId = await ctx.db.insert("books", {
        userId,
        bookmeterId,
        totalPages: 0,
        totalCharacters,
        pagesRead: 0,
        charactersRead: 0,
      });
      book = (await ctx.db.get(bookId))!;
    } else if (book.totalCharacters !== totalCharacters) {
      await ctx.db.patch(book._id, { totalCharacters });
    }
    const pagesRead =
      totalCharacters === 0
        ? book.pagesRead
        : Math.floor((charactersRead / totalCharacters) * book.totalPages);
    const pagesDelta = pagesRead - book.pagesRead;
    const charactersDelta = charactersRead - book.charactersRead;
    if (pagesDelta !== 0) {
      await ctx.db.patch(book._id, { pagesRead, charactersRead });
      await ctx.db.insert("readingUpdates", {
        userId,
        bookId: book._id,
        bookmeterId,
        pagesRead,
        charactersRead,
        pagesDelta,
        charactersDelta,
      });
    }
    return pagesRead;
  },
});

export const feed = query({
  args: { paginationOpts: paginationOptsValidator },
  handler: async (ctx, { paginationOpts }) => {
    const userId = await requireUserId(ctx);
    return ctx.db
      .query("readingUpdates")
      .withIndex("by_user", (q) => q.eq("userId", userId))
      .order("desc")
      .paginate(paginationOpts);
  },
});

const RECENT_UPDATES_SCANNED = 500;

export const recent = query({
  args: { limit: v.number() },
  handler: async (ctx, { limit }) => {
    const userId = await requireUserId(ctx);
    const updates = await ctx.db
      .query("readingUpdates")
      .withIndex("by_user", (q) => q.eq("userId", userId))
      .order("desc")
      .take(RECENT_UPDATES_SCANNED);
    const seen = new Set<Id<"books">>();
    const books = [];
    for (const update of updates) {
      if (books.length >= limit) break;
      if (seen.has(update.bookId)) continue;
      seen.add(update.bookId);
      const book = await ctx.db.get(update.bookId);
      if (book === null) continue;
      const finished =
        (book.totalPages > 0 && book.pagesRead >= book.totalPages) ||
        (book.totalCharacters > 0 && book.charactersRead >= book.totalCharacters);
      if (finished) continue;
      books.push({
        bookmeterId: book.bookmeterId,
        pagesRead: book.pagesRead,
        totalPages: book.totalPages,
        charactersRead: book.charactersRead,
        totalCharacters: book.totalCharacters,
        lastReadAt: update._creationTime,
      });
    }
    return books;
  },
});

export const bookFeed = query({
  args: { bookmeterId: v.number(), paginationOpts: paginationOptsValidator },
  handler: async (ctx, { bookmeterId, paginationOpts }) => {
    const userId = await requireUserId(ctx);
    const book = await requireBook(ctx, userId, bookmeterId);
    return ctx.db
      .query("readingUpdates")
      .withIndex("by_book", (q) => q.eq("bookId", book._id))
      .order("desc")
      .paginate(paginationOpts);
  },
});
