package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.Optional;

/**
 * Le compte du portail d'un usager, tel que le personnel le voit au dossier (US-645, ADR-0244) : son identifiant, s'il
 * est actif, s'il a un second facteur et des questions de récupération, et sa suspension en vigueur avec son motif. Ni
 * secret, ni énoncé, ni date de connexion. Les gardes sont celles de l'appelant.
 */
public class LireLeCompteDuPortail {

    private final Sources sources;

    /** Ce que la lecture réunit. */
    public record Sources(DepotComptes comptes, DepotSecondsFacteurs facteurs, DepotQuestionsDeRecuperation questions,
                          DepotSuspensionsDeComptes suspensions) {
    }

    /** La suspension en vigueur : son motif typé et son début. */
    public record VueSuspension(String motif, Instant depuis) {
    }

    /** @param suspension nulle si le compte n'est pas suspendu */
    public record VueCompteDuPortail(String identifiant, boolean actif, boolean secondFacteurConfigure,
                                     boolean questionsDefinies, VueSuspension suspension) {
    }

    public LireLeCompteDuPortail(Sources sources) {
        this.sources = sources;
    }

    /** Le compte de la fiche dans l'établissement du contexte, s'il en a un. */
    public Optional<VueCompteDuPortail> vue(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return AccesAuPortail.compteDeLaFiche(sources.comptes(), contexte, usager).map(compte -> vue(contexte, compte));
    }

    private VueCompteDuPortail vue(ContexteAutorisation contexte, CompteUtilisateur compte) {
        VueSuspension suspension = sources.suspensions().enVigueurDuCompte(contexte, compte.identifiant()).stream()
                .findFirst().map(LireLeCompteDuPortail::vue).orElse(null);
        return new VueCompteDuPortail(compte.identifiant(), compte.estActif(),
                sources.facteurs().parCompte(compte.identifiant()).filter(SecondFacteur::estActif).isPresent(),
                sources.questions().parCompte(compte.identifiant()).isPresent(), suspension);
    }

    private static VueSuspension vue(SuspensionDeCompte suspension) {
        return new VueSuspension(suspension.motif().name(), suspension.suspendueLe());
    }
}
