package org.batfish.grammar.fortios.parsing;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.Token;
import org.batfish.grammar.BatfishLexer;

/** FortiOS lexer base class providing additional functionality on top of {@link BatfishLexer}. */
public abstract class FortiosBaseLexer extends BatfishLexer {

  public FortiosBaseLexer(CharStream input) {
    super(input);
  }

  @Override
  public final void emit(Token token) {
    super.emit(token);
    if (token.getChannel() != HIDDEN) {
      _secondToLastTokenType = _lastTokenType;
      _lastTokenType = token.getType();
    }
  }

  /** Called on each config: opens a block. */
  protected final void configOpened() {
    _configDepth++;
  }

  /** Called on each end: closes a block. Returns whether it closes a VDOM wrapper. */
  protected final boolean configClosed() {
    boolean closesWrapper = _inWrapper && _configDepth == 1;
    _configDepth = Math.max(0, _configDepth - 1);
    if (_configDepth < _systemInterfaceDepth) {
      _systemInterfaceDepth = 0;
    }
    if (_configDepth < _sdwanDepth) {
      _sdwanDepth = 0;
    }
    if (closesWrapper) {
      _inWrapper = false;
      _inVdomWrapper = false;
    }
    return closesWrapper;
  }

  /** Whether the config just opened is at the top level, so it can be config global or vdom. */
  protected final boolean startsWrapper() {
    return _configDepth == 1 && !_inWrapper;
  }

  /** Marks the open top-level config as config vdom ({@code vdom}) or config global. */
  protected final void enterWrapper(boolean vdom) {
    _inWrapper = true;
    _inVdomWrapper = vdom;
  }

  /** Whether the next edit or next is directly under a top-level config vdom. */
  protected final boolean atVdomWrapperTop() {
    return _inVdomWrapper && _configDepth == 1;
  }

  /** Marks the open config block as config system sdwan. */
  protected final void sdwanOpened() {
    _sdwanDepth = _configDepth;
  }

  /** Whether the current position is inside config system sdwan. */
  protected final boolean inSdwan() {
    return _sdwanDepth > 0;
  }

  /** Marks the open config block as config system interface. */
  protected final void systemInterfaceOpened() {
    _systemInterfaceDepth = _configDepth;
  }

  /** Whether the current position is inside config system interface. */
  protected final boolean inSystemInterface() {
    return _systemInterfaceDepth > 0;
  }

  protected final int lastTokenType() {
    return _lastTokenType;
  }

  protected final int secondToLastTokenType() {
    return _secondToLastTokenType;
  }

  // config blocks open at the current position, counted in the lexer so that parser error recovery
  // cannot misplace the end of a VDOM wrapper.
  private int _configDepth;
  private boolean _inWrapper;
  // depth of the open config system sdwan block, or 0 outside it
  private int _sdwanDepth;
  // depth of the open config system interface block, or 0 outside it
  private int _systemInterfaceDepth;
  private boolean _inVdomWrapper;
  private int _lastTokenType = -1;
  private int _secondToLastTokenType = -1;
}
