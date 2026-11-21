package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de lecture des mandats confiés aux partenaires (critère 8.5, ADR-0047), pour la confirmation d'un
 * service par le partenaire : les mandats de la personne qui agit au nom d'un partenaire, rien d'autre. Les
 * mandats appartiennent au module des partenaires; sans lui, personne n'en a.
 */
public interface MandatsDesPartenaires {

    /**
     * Les mandats sur lesquels la personne peut confirmer un service : ceux de son partenaire, si son compte
     * y est rattaché, que le partenaire est actif, que son type confirme les services et que l'usager admet le
     * partage avec les partenaires.
     */
    List<MandatConfie> deLaPersonne(ContexteAutorisation contexte);

    /** Ce qu'un mandat dit au suivi des services rendus. */
    record MandatConfie(UUID demande, IdentifiantEquipe equipe, Instant depuis, Optional<Instant> jusquA) {

        public MandatConfie {
            jusquA = jusquA == null ? Optional.empty() : jusquA;
        }

        /** Vrai si le mandat porte sur la demande de l'occurrence et la couvrait au début prévu de celle-ci. */
        public boolean couvre(OccurrencePrevue prevue) {
            Instant debut = prevue.periode().debut();
            return prevue.demande().filter(demande::equals).isPresent() && !debut.isBefore(depuis)
                    && jusquA.filter(fin -> !debut.isBefore(fin)).isEmpty();
        }
    }
}
