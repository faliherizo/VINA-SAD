package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.usager.ConsequencesDeLaFusion;
import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.consentement.DepotReportsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.ReportDeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.DepotAvisAuxComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les dépôts du compte de l'usager à la fusion (US-647) en mémoire : suspensions, avis aux comptes, reports de
 * consentement, cloisonnés par établissement comme les adaptateurs réels; et des suites de décision sans conséquence,
 * pour les essais qui ne portent que sur la file des doublons.
 */
public final class CompteEtFusionEnMemoire {

    private CompteEtFusionEnMemoire() {
    }

    /** Une fusion qui n'a aucune conséquence sur les accès, exécutée telle quelle. */
    public static GererLesDoublonsDUsagers.Suites sansConsequence() {
        return new GererLesDoublonsDUsagers.Suites(new ConsequencesDeLaFusion() {
            @Override
            public Effet fusionner(ContexteAutorisation contexte, DoublonDUsagers fusionne) {
                return Effet.AUCUN;
            }

            @Override
            public Effet annuler(ContexteAutorisation contexte, DoublonDUsagers annule) {
                return Effet.AUCUN;
            }

            @Override
            public Effet constatee(ContexteAutorisation contexte, DoublonDUsagers doublon) {
                return Effet.AUCUN;
            }
        }, new ContinuiteEnMemoire.Transaction()::executer);
    }

    /** Les suspensions, remplacées à l'écriture par identifiant. */
    public static final class Suspensions implements DepotSuspensionsDeComptes {

        public final List<SuspensionDeCompte> contenu = new ArrayList<>();

        @Override
        public void enregistrer(SuspensionDeCompte suspension) {
            contenu.removeIf(existante -> existante.identifiant().equals(suspension.identifiant()));
            contenu.add(suspension);
        }

        @Override
        public List<SuspensionDeCompte> parCause(ContexteAutorisation contexte, UUID cause) {
            return contenu.stream().filter(suspension -> suspension.etablissement().equals(contexte.etablissement()))
                    .filter(suspension -> suspension.cause().equals(cause)).toList();
        }

        @Override
        public List<SuspensionDeCompte> enVigueurDuCompte(ContexteAutorisation contexte, String compte) {
            return contenu.stream().filter(suspension -> suspension.etablissement().equals(contexte.etablissement()))
                    .filter(suspension -> suspension.compte().equals(compte))
                    .filter(SuspensionDeCompte::estEnVigueur)
                    .sorted(java.util.Comparator.comparing(SuspensionDeCompte::suspendueLe).reversed()).toList();
        }
    }

    /** Les avis aux comptes, remplacés à l'écriture par identifiant. */
    public static final class Avis implements DepotAvisAuxComptes {

        public final List<AvisAuCompte> contenu = new ArrayList<>();

        @Override
        public void enregistrer(AvisAuCompte avis) {
            contenu.removeIf(existant -> existant.identifiant().equals(avis.identifiant()));
            contenu.add(avis);
        }

        @Override
        public List<AvisAuCompte> nonLusDe(ContexteAutorisation contexte, String compte) {
            return contenu.stream().filter(avis -> avis.etablissement().equals(contexte.etablissement()))
                    .filter(avis -> avis.compte().equals(compte)).filter(avis -> !avis.estLu()).toList();
        }

        @Override
        public Optional<AvisAuCompte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream().filter(avis -> avis.etablissement().equals(contexte.etablissement()))
                    .filter(avis -> avis.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public List<AvisAuCompte> parCause(ContexteAutorisation contexte, UUID cause) {
            return contenu.stream().filter(avis -> avis.etablissement().equals(contexte.etablissement()))
                    .filter(avis -> avis.cause().equals(cause)).toList();
        }
    }

    /** Les reports de consentement, remplacés à l'écriture par identifiant. */
    public static final class Reports implements DepotReportsDeConsentement {

        public final List<ReportDeConsentement> contenu = new ArrayList<>();

        @Override
        public void enregistrer(ReportDeConsentement report) {
            contenu.removeIf(existant -> existant.identifiant().equals(report.identifiant()));
            contenu.add(report);
        }

        @Override
        public List<ReportDeConsentement> parCause(ContexteAutorisation contexte, UUID cause) {
            return contenu.stream().filter(report -> report.etablissement().equals(contexte.etablissement()))
                    .filter(report -> report.cause().equals(cause)).toList();
        }
    }
}
