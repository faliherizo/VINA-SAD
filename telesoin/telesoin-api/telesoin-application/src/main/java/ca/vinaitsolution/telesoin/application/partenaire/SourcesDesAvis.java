package ca.vinaitsolution.telesoin.application.partenaire;

import java.util.List;

/**
 * Les sources des modifications dont le portail avise le partenaire (US-617, ADR-0218), inscrites par la
 * composition : la liste est une donnée de configuration, et une source de plus n'en modifie aucune autre.
 */
public record SourcesDesAvis(List<SourceDesAvis> sources) {

    public SourcesDesAvis {
        sources = List.copyOf(sources);
    }

    /** Aucune source : le portail n'avise que des faits qu'il relit lui-même (orientations, mandats, ententes). */
    public static SourcesDesAvis aucune() {
        return new SourcesDesAvis(List.of());
    }
}
