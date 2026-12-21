package com.pdg.adventure.server.storage.mongo;

import com.mongodb.DBRef;
import org.springframework.data.mongodb.core.convert.LazyLoadingProxy;

import java.util.function.Function;

/** Reads what a lazy {@code @DBRef} already knows, without loading the document it points at. */
public final class LazyReferences {

    private LazyReferences() {
    }

    /**
     * The id of the referenced document. For a lazy reference it comes from the reference itself, so the document (a
     * picture's bytes, say) is not loaded, and the id is found even if the document no longer exists.
     *
     * @param anIdGetter reads the id of a document that is already in memory
     * @return the id, or {@code null} if there is no reference
     */
    public static <T> String idOf(T aReferencedDocument, Function<T, String> anIdGetter) {
        if (aReferencedDocument == null) {
            return null;
        }
        if (aReferencedDocument instanceof LazyLoadingProxy proxy && proxy.toDBRef() instanceof DBRef reference) {
            return reference.getId().toString();
        }
        return anIdGetter.apply(aReferencedDocument);
    }
}
