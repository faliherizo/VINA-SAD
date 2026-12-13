package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.ComptesAuxDossiersFusionnes;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAvisAuxComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.EffetDeLaFusionSurLesComptes;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.NatureDAvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les comptes d'usager à la fusion de deux dossiers, et à son annulation (critère 19.7, US-647, ADR-0244) : la
 * répartition se décide au domaine ({@link ComptesAuxDossiersFusionnes}); ici, elle s'exécute. Le compte du dossier
 * versé suit le dossier conservé — sa session s'y ouvrira — ou, si le conservé a déjà le sien, il est suspendu pour un
 * motif typé, son titulaire avisé par courriel, et l'autre avisé à sa prochaine connexion.
 *
 * <p>L'annulation lève les suspensions que cette fusion a causées, et elles seules, réactive les comptes tels
 * qu'ils étaient, et avise chaque compte touché. Rejouée, elle ne réactive ni n'avise une seconde fois.
 */
public class ComptesALaFusion {

    /** Ce que les comptes à la fusion lisent et écrivent. */
    public record Sources(DepotComptes comptes, DepotSuspensionsDeComptes suspensions, DepotAvisAuxComptes avis,
                          DepotUsagers usagers) {
    }

    /** L'effet sur les comptes, et le nombre d'avis partis par courriel. */
    public record Effet(EffetDeLaFusionSurLesComptes effet, int courrielsRemis) {
    }

    private final Sources sources;
    private final AvisDeFusionParCourriel courriel;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public ComptesALaFusion(Sources sources, AvisDeFusionParCourriel courriel, Clock horloge,
                            Supplier<UUID> identifiants) {
        this.sources = sources;
        this.courriel = courriel;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Applique la fusion causée par ce doublon aux comptes des deux côtés. */
    public Effet appliquer(ContexteAutorisation contexte, UUID cause, ComptesAuxDossiersFusionnes.Cotes cotes) {
        ComptesAuxDossiersFusionnes repartis = ComptesAuxDossiersFusionnes.repartir(cotes,
                sources.comptes().deLEtablissement(contexte, contexte.etablissement()));
        Instant maintenant = horloge.instant();
        int remis = (int) repartis.aSuspendre().stream()
                .filter(compte -> suspendre(contexte, compte, cause, maintenant)).count();
        repartis.rediriges().forEach(compte -> aviser(compte, NatureDAvisAuCompte.DOSSIER_REGROUPE, cause, maintenant));
        repartis.conserves().forEach(compte ->
                aviser(compte, NatureDAvisAuCompte.AUTRE_COMPTE_SUSPENDU, cause, maintenant));
        return new Effet(effetDe(repartis), remis);
    }

    /** Rétablit les comptes tels qu'ils étaient avant la fusion causée par ce doublon. Idempotente. */
    public void retablir(ContexteAutorisation contexte, UUID cause) {
        Instant maintenant = horloge.instant();
        Set<String> touches = new LinkedHashSet<>();
        sources.suspensions().parCause(contexte, cause).stream().filter(SuspensionDeCompte::estEnVigueur)
                .forEach(suspension -> touches.add(lever(contexte, suspension, maintenant)));
        List<AvisAuCompte> avis = sources.avis().parCause(contexte, cause);
        avis.stream().map(AvisAuCompte::compte).forEach(touches::add);
        avis.stream().filter(deja -> deja.nature() == NatureDAvisAuCompte.FUSION_ANNULEE).map(AvisAuCompte::compte)
                .forEach(touches::remove);
        touches.forEach(compte -> sources.avis().enregistrer(new AvisAuCompte(identifiants.get(),
                contexte.etablissement(), compte, NatureDAvisAuCompte.FUSION_ANNULEE, cause, maintenant,
                Optional.empty())));
    }

    /** L'effet que ce doublon a eu sur les comptes, tel que ses avis le gardent. */
    public EffetDeLaFusionSurLesComptes constate(ContexteAutorisation contexte, UUID cause) {
        Set<NatureDAvisAuCompte> natures = new LinkedHashSet<>();
        sources.avis().parCause(contexte, cause).forEach(avis -> natures.add(avis.nature()));
        if (natures.contains(NatureDAvisAuCompte.FUSION_ANNULEE)) {
            return EffetDeLaFusionSurLesComptes.RETABLI;
        }
        if (natures.contains(NatureDAvisAuCompte.AUTRE_COMPTE_SUSPENDU)) {
            return EffetDeLaFusionSurLesComptes.SUSPENDU;
        }
        return natures.isEmpty() ? EffetDeLaFusionSurLesComptes.AUCUN : EffetDeLaFusionSurLesComptes.REDIRIGE;
    }

    private boolean suspendre(ContexteAutorisation contexte, CompteUtilisateur compte, UUID cause, Instant le) {
        compte.desactiver();
        sources.comptes().enregistrer(compte);
        sources.suspensions().enregistrer(SuspensionDeCompte.commencer(identifiants.get(), compte,
                MotifDeSuspension.FUSION_DE_DOSSIERS, cause, le));
        return sources.usagers().parIdentifiant(contexte, IdentifiantUsager.de(compte.identifiantMetier()))
                .map(fiche -> courriel.aviserDeLaSuspension(contexte.etablissement(), fiche)).orElse(false);
    }

    /*
     * La suspension se lève d'abord : le compte ne se réactive que si plus aucune ne le tient (US-645) — un décès
     * signalé pendant la fusion le garde fermé quand celle-ci est annulée.
     */
    private String lever(ContexteAutorisation contexte, SuspensionDeCompte suspension, Instant le) {
        sources.suspensions().enregistrer(suspension.lever(le));
        sources.comptes().parIdentifiantDeConnexion(suspension.compte())
                .filter(compte -> compte.etablissement().equals(contexte.etablissement()))
                .filter(compte -> sources.suspensions().enVigueurDuCompte(contexte, compte.identifiant()).isEmpty())
                .ifPresent(compte -> {
                    compte.reactiver();
                    sources.comptes().enregistrer(compte);
                });
        return suspension.compte();
    }

    private void aviser(CompteUtilisateur compte, NatureDAvisAuCompte nature, UUID cause, Instant le) {
        sources.avis().enregistrer(AvisAuCompte.emettre(identifiants.get(), compte, nature, cause, le));
    }

    private static EffetDeLaFusionSurLesComptes effetDe(ComptesAuxDossiersFusionnes repartis) {
        if (!repartis.aSuspendre().isEmpty()) {
            return EffetDeLaFusionSurLesComptes.SUSPENDU;
        }
        return repartis.rediriges().isEmpty() ? EffetDeLaFusionSurLesComptes.AUCUN
                : EffetDeLaFusionSurLesComptes.REDIRIGE;
    }
}
