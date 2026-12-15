package com.urbanmove.shared;

import com.urbanmove.shared.ports.out.ObjectStore;
import java.util.List;
import java.util.TreeMap;

public final class InMemoryObjectStore implements ObjectStore {

  public final TreeMap<String, String> files = new TreeMap<>();
  public String failWhenWritingUnder;
  public boolean failWhenDeleting;

  @Override
  public String read(String key) {
    if (!files.containsKey(key)) {
      throw new IllegalStateException("No such file: " + key);
    }
    return files.get(key);
  }

  @Override
  public void write(String key, String content) {
    if (failWhenWritingUnder != null && key.startsWith(failWhenWritingUnder)) {
      throw new IllegalStateException("S3 is not available");
    }
    files.put(key, content);
  }

  @Override
  public List<String> list(String prefix) {
    return files.keySet().stream().filter(key -> key.startsWith(prefix)).toList();
  }

  @Override
  public void delete(List<String> keys) {
    if (failWhenDeleting) {
      throw new IllegalStateException("S3 is not available");
    }
    keys.forEach(files::remove);
  }
}
