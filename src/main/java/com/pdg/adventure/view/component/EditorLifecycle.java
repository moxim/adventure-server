package com.pdg.adventure.view.component;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.function.SerializableRunnable;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParameters;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;

import com.pdg.adventure.view.adventure.AdventuresMainLayout;
import com.pdg.adventure.view.support.HistoryNavigation;
import com.pdg.adventure.view.support.UserDialogs;

/**
 * Everything an editor does around its form: the Cancel/Reset/Back/Save buttons, knowing whether there is something to
 * save, asking before unsaved changes are left behind, and telling the author when saving failed.
 * <p>
 * A view owns one, binds its fields to {@link #binder()}, places {@link #buttons()}, says what saving and going back
 * mean, passes its {@code beforeLeave} on, and calls {@link #load} when it is entered.
 *
 * @param <T> the bean the form edits
 */
public final class EditorLifecycle<T> implements Serializable {

    private static final Logger LOG = LoggerFactory.getLogger(EditorLifecycle.class);

    /** Stores the bean, which already holds the form's values. Whatever it throws is shown to the author. */
    @FunctionalInterface
    public interface SaveStep<T> extends Serializable {
        void save(T aBean) throws Exception;
    }

    /** Decides whether a valid form is saved: call {@code aProceed} now, later (after a question), or not at all. */
    @FunctionalInterface
    public interface PreSaveCheck extends Serializable {
        void check(Runnable aProceed);
    }

    /** Where Back leads. */
    public record BackTarget(Class<? extends Component> view, RouteParameters parameters, QueryParameters query) {

        public BackTarget(Class<? extends Component> aView, RouteParameters someParameters) {
            this(aView, someParameters, QueryParameters.empty());
        }
    }

    private final Binder<T> binder;
    private final String subject;
    private final ResetBackSaveView buttons = new ResetBackSaveView();

    private SerializableSupplier<BackTarget> backTarget = () -> null;
    private SaveStep<T> saveStep = _ -> {
    };
    private SerializableRunnable savedAction = () -> {
    };
    private SerializableRunnable resetAction = () -> {
    };
    private SerializableRunnable refreshAction = () -> {
    };
    private SerializableSupplier<Boolean> extraCondition = () -> true;
    private PreSaveCheck preSaveCheck = Runnable::run;

    private transient T bean;
    private boolean markedAsChanged;
    // Writing the bean empties the binder's list of changes, so a save that fails afterwards must be remembered here.
    private boolean writtenButNotSaved;

    /** @param aSubject what is edited, as it reads in "Could not save ...", e.g. "the location" */
    public EditorLifecycle(Class<T> aBeanType, String aSubject) {
        binder = new Binder<>(aBeanType);
        subject = aSubject;
        binder.addStatusChangeListener(_ -> refresh());

        buttons.getBack().addClickListener(_ -> back());
        buttons.getSave().addClickListener(_ -> save());
        buttons.getReset().addClickListener(_ -> reset());
        buttons.getCancel().addClickShortcut(Key.ESCAPE);
        buttons.getSave().setEnabled(false);
        buttons.getReset().setEnabled(false);
    }

    public Binder<T> binder() {
        return binder;
    }

    public ResetBackSaveView buttons() {
        return buttons;
    }

    /** Asked whenever the author goes back; null while there is nowhere to go yet. */
    public void onBack(SerializableSupplier<BackTarget> aTarget) {
        backTarget = aTarget;
    }

    public void onSave(SaveStep<T> aStep) {
        saveStep = aStep;
    }

    /** Runs after a successful save, when the form is clean again. */
    public void onSaved(SerializableRunnable anAction) {
        savedAction = anAction;
    }

    /** Runs after the fields got their loaded values back, for what the binder does not know of. */
    public void onReset(SerializableRunnable anAction) {
        resetAction = anAction;
    }

    /** Runs whenever the buttons were brought up to date. */
    public void onRefresh(SerializableRunnable anAction) {
        refreshAction = anAction;
    }

    /** Something besides the fields that must hold before the form can be saved. */
    public void alsoValidWhen(SerializableSupplier<Boolean> aCondition) {
        extraCondition = aCondition;
    }

    public void checkBeforeSave(PreSaveCheck aCheck) {
        preSaveCheck = aCheck;
    }

    /** Fills the form; it is clean afterwards. */
    public void load(T aBean) {
        bean = aBean;
        markedAsChanged = false;
        writtenButNotSaved = false;
        binder.readBean(aBean);
        refresh();
    }

    /** Shows another bean instead; unlike after {@link #load}, a save that failed before is still to be repeated. */
    public void replaceBean(T aBean) {
        bean = aBean;
        binder.readBean(aBean);
        refresh();
    }

    public T bean() {
        return bean;
    }

    /** Reports a change the binder does not see, such as an uploaded file. */
    public void markChanged() {
        markedAsChanged = true;
        refresh();
    }

    public boolean isDirty() {
        return canBeReset() || writtenButNotSaved;
    }

    // After a failed save the bean already holds the new values, so there is nothing to go back to.
    private boolean canBeReset() {
        return binder.hasChanges() || markedAsChanged;
    }

    /** Brings the buttons up to date, e.g. after the extra condition changed. */
    public void refresh() {
        buttons.getSave().setEnabled(isDirty() && binder.isValid() && extraCondition.get());
        buttons.getReset().setEnabled(canBeReset());
        refreshAction.run();
    }

    private void reset() {
        binder.readBean(bean);
        markedAsChanged = false;
        resetAction.run();
        refresh();
    }

    /** @return whether the form was saved; false too if the pre-save check put it off */
    public boolean save() {
        if (!binder.validate().isOk() || !extraCondition.get()) {
            return false;
        }
        boolean[] saved = {false};
        preSaveCheck.check(() -> saved[0] = writeAndSave());
        return saved[0];
    }

    private boolean writeAndSave() {
        try {
            binder.writeBean(bean);
            // Like the binder's changes, a marked change is in the bean now; the form stays unsaved through this flag.
            markedAsChanged = false;
            writtenButNotSaved = true;
            saveStep.save(bean);
        } catch (Exception e) {
            LOG.error("Could not save {}", subject, e);
            UserDialogs.showError("Could not save " + subject + ": " + e.getMessage());
            refresh();
            return false;
        }
        writtenButNotSaved = false;
        refresh();
        savedAction.run();
        return true;
    }

    public void back() {
        BackTarget target = backTarget.get();
        if (target != null) {
            HistoryNavigation.navigateUp(target.view(), target.parameters(), target.query(), isDirty());
        }
    }

    public void beforeLeave(BeforeLeaveEvent anEvent) {
        AdventuresMainLayout.checkIfUserWantsToLeavePage(anEvent, isDirty());
    }
}
