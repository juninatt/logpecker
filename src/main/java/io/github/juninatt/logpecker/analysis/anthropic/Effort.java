package io.github.juninatt.logpecker.analysis.anthropic;

/** How much work the model puts into an answer. More effort costs more tokens. */
public enum Effort {
  /** Quick and cheap. */
  LOW,
  /** A balance between cost and thoroughness. */
  MEDIUM,
  /** Thorough. */
  HIGH,
  /** More thorough than {@link #HIGH}. */
  XHIGH,
  /** As thorough as the model can be. */
  MAX
}
