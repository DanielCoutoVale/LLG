package llg;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class ArchitectureTest {
 @Test void allModulesInitiallyIsolated() throws Exception {
  Path modules=Path.of("../modules");
  try(var paths=Files.list(modules)) {
   var dirs=paths.filter(Files::isDirectory).toList();
   assertEquals(22,dirs.size());
   for(var dir:dirs) assertTrue(Files.exists(dir.resolve("src/main/java/module-info.java")));
  }
 }
}
