package org.batfish.minesweeper.bdd;

import com.google.errorprone.annotations.FormatMethod;
import java.util.Objects;
import javax.annotation.Nonnull;
import org.batfish.minesweeper.collections.PList;

public class TransferParam {
  public enum CallContext {
    EXPR_CALL,
    STMT_CALL,
    NONE
  }

  public enum ChainContext {
    CONJUNCTION,
    DISJUNCTION,
    NONE
  }

  private int _indent;

  private @Nonnull PList<String> _scopes;

  private CallContext _callContext;

  private ChainContext _chainContext;

  private boolean _defaultAcceptLocal;

  private boolean _readIntermediateBgpAttributes;

  private boolean _writeIntermediateBgpAttributes;

  private final boolean _debug;

  public TransferParam(boolean debug) {
    _callContext = CallContext.NONE;
    _chainContext = ChainContext.NONE;
    _indent = 0;
    _scopes = PList.empty();
    _defaultAcceptLocal = false;
    _readIntermediateBgpAttributes = false;
    _writeIntermediateBgpAttributes = false;
    _debug = debug;
  }

  private TransferParam(TransferParam p) {
    _callContext = p._callContext;
    _chainContext = p._chainContext;
    _indent = p._indent;
    _scopes = p._scopes;
    _defaultAcceptLocal = p._defaultAcceptLocal;
    _readIntermediateBgpAttributes = p._readIntermediateBgpAttributes;
    _writeIntermediateBgpAttributes = p._writeIntermediateBgpAttributes;
    _debug = p._debug;
  }

  public CallContext getCallContext() {
    return _callContext;
  }

  public ChainContext getChainContext() {
    return _chainContext;
  }

  public boolean getDefaultAcceptLocal() {
    return _defaultAcceptLocal;
  }

  public boolean getReadIntermediateBgpAtttributes() {
    return _readIntermediateBgpAttributes;
  }

  public boolean getWriteIntermediateBgpAttributes() {
    return _writeIntermediateBgpAttributes;
  }

  public boolean getInitialCall() {
    return _indent == 0;
  }

  public String getScope() {
    return _scopes.get(0);
  }

  public TransferParam setCallContext(CallContext cc) {
    TransferParam ret = new TransferParam(this);
    ret._callContext = cc;
    return ret;
  }

  public TransferParam setChainContext(ChainContext cc) {
    TransferParam ret = new TransferParam(this);
    ret._chainContext = cc;
    return ret;
  }

  public TransferParam setDefaultAcceptLocal(boolean defaultAcceptLocal) {
    TransferParam ret = new TransferParam(this);
    ret._defaultAcceptLocal = defaultAcceptLocal;
    return ret;
  }

  public TransferParam setReadIntermediateBgpAttributes(boolean b) {
    TransferParam ret = new TransferParam(this);
    ret._readIntermediateBgpAttributes = b;
    return ret;
  }

  public TransferParam setWriteIntermediateBgpAttributes(boolean b) {
    TransferParam ret = new TransferParam(this);
    ret._writeIntermediateBgpAttributes = b;
    return ret;
  }

  public TransferParam enterScope(String name) {
    TransferParam ret = new TransferParam(this);
    ret._scopes = ret._scopes.plus(name);
    return ret;
  }

  public TransferParam indent() {
    TransferParam ret = new TransferParam(this);
    ret._indent = _indent + 1;
    return ret;
  }

  @FormatMethod
  public void debug(String fmt, Object... args) {
    if (_debug) {
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < _indent; i++) {
        sb.append("    ");
      }
      String s = _scopes.get(0);
      String scope = (s == null ? "" : s);
      sb.append("[");
      sb.append(scope);
      sb.append("]: ");
      sb.append(String.format(fmt, args));
      System.out.println(sb);
    }
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof TransferParam)) {
      return false;
    }
    TransferParam that = (TransferParam) o;
    return _indent == that._indent
        && _defaultAcceptLocal == that._defaultAcceptLocal
        && _readIntermediateBgpAttributes == that._readIntermediateBgpAttributes
        && _writeIntermediateBgpAttributes == that._writeIntermediateBgpAttributes
        && _debug == that._debug
        && _scopes.equals(that._scopes)
        && _callContext == that._callContext
        && _chainContext == that._chainContext;
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        _indent,
        _scopes,
        _callContext,
        _chainContext,
        _defaultAcceptLocal,
        _readIntermediateBgpAttributes,
        _writeIntermediateBgpAttributes,
        _debug);
  }
}
