package com.pdg.adventure.model.reference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

import com.pdg.adventure.model.action.*;
import com.pdg.adventure.model.condition.*;
import com.pdg.adventure.model.reference.Reference.Kind;

/** What each action and condition points at: the acceptance table of the registries spec, one row per line. */
class ReferencesTest {

    private static Reference ref(Kind aKind, String aKey) {
        return new Reference(aKind, aKey);
    }

    private static <T> T with(Supplier<T> aNew, java.util.function.Consumer<T> aSetUp) {
        T data = aNew.get();
        aSetUp.accept(data);
        return data;
    }

    private static Arguments row(String aName, Object aData, Reference... someExpected) {
        return Arguments.of(aName, aData, List.of(someExpected));
    }

    static Stream<Arguments> table() {
        return Stream.of(
                row("Take", with(TakeActionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("Drop", with(DropActionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("Wear", with(WearActionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("Remove", with(RemoveActionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("Destroy", with(DestroyActionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("Light", with(LightActionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("MoveItem", with(MoveItemActionData::new, d -> { d.setThingId("i"); d.setDestinationId("c"); }),
                    ref(Kind.ITEM, "i"), ref(Kind.CONTAINER, "c")),
                row("Create", with(CreateActionData::new, d -> { d.setThingId("i"); d.setContainerId("c"); }),
                    ref(Kind.ITEM, "i"), ref(Kind.CONTAINER, "c")),
                row("ListAt", with(ListAtActionData::new, d -> d.setContainerId("c")), ref(Kind.CONTAINER, "c")),
                row("AutoTake2", with(AutoTake2ActionData::new, d -> d.setContainerId("c")), ref(Kind.CONTAINER, "c")),
                row("DoAll inside", with(DoAllActionData::new, d -> {
                    d.setScope(DoAllScope.INSIDE);
                    d.setContainerId("c");
                }), ref(Kind.CONTAINER, "c")),
                row("DoAll here, with a place left over", with(DoAllActionData::new, d -> d.setContainerId("c"))),
                row("Describe", with(DescribeActionData::new, d -> d.setTargetId("i")), ref(Kind.ITEM, "i")),
                row("MovePlayer", with(MovePlayerActionData::new, d -> d.setLocationId("l")), ref(Kind.LOCATION, "l")),
                row("Here", with(HereConditionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("Worn", with(WornConditionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("Carried", with(CarriedConditionData::new, d -> d.setThingId("i")), ref(Kind.ITEM, "i")),
                row("ItemAt", with(ItemAtConditionData::new, d -> { d.setThingId("i"); d.setLocationId("l"); }),
                    ref(Kind.ITEM, "i"), ref(Kind.LOCATION, "l")),
                row("PlayerAt", with(PlayerAtConditionData::new, d -> d.setLocationId("l")), ref(Kind.LOCATION, "l")),
                row("SetVariable", new SetVariableActionData("v", 3), ref(Kind.VARIABLE, "v")),
                row("IncrementVariable", with(IncrementVariableActionData::new, d -> d.setVariableName("v")),
                    ref(Kind.VARIABLE, "v")),
                row("DecrementVariable", with(DecrementVariableActionData::new, d -> d.setVariableName("v")),
                    ref(Kind.VARIABLE, "v")),
                row("Random", with(RandomActionData::new, d -> d.setVariableName("v")), ref(Kind.VARIABLE, "v")),
                row("Print", with(PrintActionData::new, d -> d.setVariableName("v")), ref(Kind.VARIABLE, "v")),
                row("DiagnoseVariable", with(DiagnoseVariableActionData::new, d -> d.setVariableName("v")),
                    ref(Kind.VARIABLE, "v")),
                row("AddVariable", with(AddVariableActionData::new,
                                        d -> { d.setFirstVariableName("a"); d.setSecondVariableName("b"); }),
                    ref(Kind.VARIABLE, "a"), ref(Kind.VARIABLE, "b")),
                row("SubtractVariable", with(SubtractVariableActionData::new,
                                             d -> { d.setFirstVariableName("a"); d.setSecondVariableName("b"); }),
                    ref(Kind.VARIABLE, "a"), ref(Kind.VARIABLE, "b")),
                row("Same", with(SameConditionData::new,
                                 d -> { d.setFirstVariableName("a"); d.setSecondVariableName("b"); }),
                    ref(Kind.VARIABLE, "a"), ref(Kind.VARIABLE, "b")),
                row("Equals", with(EqualsConditionData::new, d -> d.setVariableName("v")), ref(Kind.VARIABLE, "v")),
                row("GreaterThan", with(GreaterThanConditionData::new, d -> d.setVariableName("v")),
                    ref(Kind.VARIABLE, "v")),
                row("LessThan", with(LessThanConditionData::new, d -> d.setVariableName("v")),
                    ref(Kind.VARIABLE, "v")),
                row("Message", with(MessageActionData::new, d -> d.setMessageId("m")), ref(Kind.MESSAGE, "m")),
                row("Mes", with(MesActionData::new, d -> d.setMessageId("m")), ref(Kind.MESSAGE, "m")),
                row("Picture", with(PictureActionData::new, d -> d.setPictureId("p")), ref(Kind.PICTURE, "p")),
                row("Overlay", with(OverlayActionData::new, d -> d.setPictureId("p")), ref(Kind.PICTURE, "p")),
                row("Play", with(PlayActionData::new, d -> d.setSoundId("s")), ref(Kind.SOUND, "s")),
                row("Call", with(CallActionData::new, d -> d.setSubWorkflowId("t")), ref(Kind.SUB_WORKFLOW, "t")),
                row("Noun2", with(Noun2ConditionData::new, d -> d.setNoun2Text("rock")), ref(Kind.NOUN, "rock")),
                row("Adjective2", with(Adjective2ConditionData::new, d -> d.setAdjective2Text("red")),
                    ref(Kind.ADJECTIVE, "red")),
                row("Preposition", with(PrepositionConditionData::new, d -> d.setPrepositionText("on")),
                    ref(Kind.PREPOSITION, "on")),
                row("Adverb", with(AdverbConditionData::new, d -> d.setAdverbText("slowly")),
                    ref(Kind.ADVERB, "slowly")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("table")
    void declaresWhatItPointsAt(String aName, Object aData, List<Reference> anExpected) {
        assertThat(references(aData)).containsExactlyElementsOf(anExpected);
    }

    private static List<Reference> references(Object aData) {
        return aData instanceof ActionData action ? action.references() : ((PreConditionData) aData).references();
    }

    @Test
    void aTypeThatPointsAtNothingHasNoReferences() {
        assertThat(new QuitActionData().references()).isEmpty();
        assertThat(new ChanceConditionData().references()).isEmpty();
    }

    @Test
    void blankKeysAreLeftOut() {
        MoveItemActionData moveItem = new MoveItemActionData();
        moveItem.setThingId(" ");

        assertThat(moveItem.references()).isEmpty();
        assertThat(Reference.of(ref(Kind.ITEM, null), ref(Kind.ITEM, ""), ref(Kind.ITEM, "i")))
                .containsExactly(ref(Kind.ITEM, "i"));
    }

    @Test
    void notReturnsItsWrappedConditionsReferences() {
        CarriedConditionData carried = new CarriedConditionData();
        carried.setThingId("i");
        NotConditionData not = new NotConditionData();
        not.setPreCondition(carried);

        assertThat(not.references()).containsExactly(ref(Kind.ITEM, "i"));
        assertThat(new NotConditionData().references()).isEmpty();
    }

    @Test
    void setVariableDefinesItsValue() {
        assertThat(new SetVariableActionData("v", 3)).isInstanceOfSatisfying(DefinesVariable.class, d -> {
            assertThat(d.getVariableName()).isEqualTo("v");
            assertThat(d.startValue()).isEqualTo(3);
        });
        assertThat(((DefinesVariable) new SetVariableActionData("v", null)).startValue()).isZero();
    }

    @Test
    void randomDefinesZero() {
        RandomActionData random = new RandomActionData();
        random.setVariableName("v");

        assertThat(random).isInstanceOfSatisfying(DefinesVariable.class, d -> {
            assertThat(d.getVariableName()).isEqualTo("v");
            assertThat(d.startValue()).isZero();
        });
    }
}
