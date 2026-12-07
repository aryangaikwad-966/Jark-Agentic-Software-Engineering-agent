import { describe, expect, it } from 'vitest'
import { parseUnifiedDiff } from './diffParser'

const SAMPLE = `diff --git a/src/main/java/UserController.java b/src/main/java/UserController.java
index 111..222 100644
--- a/src/main/java/UserController.java
+++ b/src/main/java/UserController.java
@@ -10,6 +10,7 @@ public class UserController {
     public void deleteUser() {
-        userService.delete(id);
+        securityService.requireAdmin();
+        userService.delete(id);
     }
 }
diff --git a/src/test/java/NewTest.java b/src/test/java/NewTest.java
new file mode 100644
--- /dev/null
+++ b/src/test/java/NewTest.java
@@ -0,0 +1,3 @@
+package com.example;
+class NewTest {}
`

describe('parseUnifiedDiff', () => {
  it('splits files and counts added/deleted lines', () => {
    const files = parseUnifiedDiff(SAMPLE)
    expect(files).toHaveLength(2)
    expect(files[0].path).toBe('src/main/java/UserController.java')
    expect(files[0].status).toBe('modified')
    expect(files[0].lines.filter((l) => l.kind === 'add')).toHaveLength(2)
    expect(files[0].lines.filter((l) => l.kind === 'del')).toHaveLength(1)
    expect(files[1].path).toBe('src/test/java/NewTest.java')
    expect(files[1].status).toBe('added')
  })

  it('returns empty for missing diff', () => {
    expect(parseUnifiedDiff(undefined)).toEqual([])
    expect(parseUnifiedDiff('')).toEqual([])
  })

  it('marks hunk and meta lines', () => {
    const files = parseUnifiedDiff(SAMPLE)
    expect(files[0].lines.some((l) => l.kind === 'hunk')).toBe(true)
    expect(files[0].lines.some((l) => l.kind === 'meta' && l.text.startsWith('---'))).toBe(true)
  })
})
