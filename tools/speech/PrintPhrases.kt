import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.learningLessons
import java.nio.file.Files
import java.nio.file.Path

fun main(args: Array<String>) {
    val output = Path.of(args.single())
    val phrases = learningLessons.flatMap { lesson ->
        lesson.exercises.filter { it.kind in setOf(Kind.LISTEN, Kind.DICTATION) }
            .map { lesson.courseId to it.phrase.target }
    }
    val lines = phrases.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        .map { (course, phrase) -> "$course\t$phrase" }
    Files.write(output, lines, Charsets.UTF_8)
}
