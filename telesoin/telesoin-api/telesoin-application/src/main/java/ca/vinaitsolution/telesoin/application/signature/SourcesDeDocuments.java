package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Le registre des types de document signables (ADR-0041) : une source par type, déclarée à la
 * configuration. Un type absent du registre n'existe pas, ni pour signer ni pour configurer une règle.
 */
public final class SourcesDeDocuments {

    private final Map<TypeDeDocument, SourceDeDocuments> parType = new LinkedHashMap<>();

    public SourcesDeDocuments(List<SourceDeDocuments> sources) {
        sources.stream().sorted(Comparator.comparing(source -> source.type().code())).forEach(source -> {
            if (parType.putIfAbsent(source.type(), source) != null) {
                throw new IllegalStateException("Deux sources déclarent le type « %s ».".formatted(source.type().code()));
            }
        });
    }

    /** La source de ce type, ou le refus de la trouver. */
    public SourceDeDocuments source(TypeDeDocument type) {
        SourceDeDocuments source = parType.get(type);
        if (source == null) {
            throw new RessourceIntrouvable("Type de document inconnu : « %s ».".formatted(type.code()));
        }
        return source;
    }

    /** La source de ce code, ou le refus de la trouver; un code mal formé n'est pas trouvé non plus. */
    public SourceDeDocuments source(String code) {
        boolean connu = parType.keySet().stream().anyMatch(type -> type.code().equals(code));
        if (!connu) {
            throw new RessourceIntrouvable("Type de document inconnu : « %s ».".formatted(code));
        }
        return source(new TypeDeDocument(code));
    }

    /** Les sources, dans l'ordre de leurs codes. */
    public List<SourceDeDocuments> toutes() {
        return List.copyOf(parType.values());
    }
}
