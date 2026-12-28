/* LanguageTool, a natural language style checker
 * Copyright (C) 2026 Daniel Naber (http://www.danielnaber.de)
 *
 * This library is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 2.1 of the License, or (at your option) any later version.
 *
 * This library is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this library; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA  02110-1301
 * USA
 */
package org.languagetool.tools;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * A {@link Supplier} that computes its value once and caches it.
 * Used instead of Guava's {@code Suppliers.memoize} so LanguageTool can run against Guava's Android flavor,
 * whose {@code Supplier} doesn't extend {@link java.util.function.Supplier}.
 */
public final class MemoizedSupplier<T> implements Supplier<T> {

  private static final Object NULL = new Object();

  private final Supplier<T> delegate;
  private volatile Object cached;

  public MemoizedSupplier(Supplier<T> delegate) {
    this.delegate = Objects.requireNonNull(delegate);
  }

  @Override
  @SuppressWarnings("unchecked")
  public T get() {
    Object value = cached;
    if (value == null) {
      synchronized (this) {
        value = cached;
        if (value == null) {
          T computed = delegate.get();
          value = computed == null ? NULL : computed;
          cached = value;
        }
      }
    }
    return value == NULL ? null : (T) value;
  }
}
