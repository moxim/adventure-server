package com.pdg.adventure.server.parser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.pdg.adventure.api.ExecutionResult;
import com.pdg.adventure.server.exception.QuitException;

class CollectedTextsTest {

    private final CollectedTexts sut = new CollectedTexts();

    @Test
    void joined_putsEachTextOnItsOwnLine_andLeavesOutNullAndBlankOnes() {
        sut.add("one");
        sut.add(null);
        sut.add("  ");
        sut.add("two");

        assertThat(sut.joined()).isEqualTo("one" + System.lineSeparator() + "two");
    }

    @Test
    void joined_withoutTexts_isEmpty() {
        assertThat(sut.joined()).isEmpty();
    }

    @Test
    void run_returnsTheResult_andAddsNothingByItself() {
        ExecutionResult result = new CommandExecutionResult(ExecutionResult.State.SUCCESS, "said");

        assertThat(sut.run(() -> result)).isSameAs(result);
        assertThat(sut.joined()).isEmpty();
    }

    @Test
    void run_whenTheGameEnds_passesTheTextsOnAheadOfThoseOfTheQuit() {
        sut.add("one");

        QuitException quit = catchThrowableOfType(QuitException.class, () -> sut.run(() -> {
            throw new QuitException("last words");
        }));

        assertThat(quit.getTextSoFar()).isEqualTo("one" + System.lineSeparator() + "last words");
    }
}
