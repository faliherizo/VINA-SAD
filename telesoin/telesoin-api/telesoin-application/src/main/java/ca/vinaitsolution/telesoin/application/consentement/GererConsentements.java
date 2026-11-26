package ca.vinaitsolution.telesoin.application.consentement;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Octroi, consultation et révocation des consentements donnés à un tiers (section 10.5 de l'avis).
 *
 * <p>Le consentement existait déjà comme objet du domaine et en base, mais aucun chemin ne permettait
 * de l'accorder ni de le révoquer : un proche aidant ne pouvait donc être habilité que par une
 * insertion manuelle. C'était l'écart le plus gênant du volet « proches aidants, RI et RPA ».
 *
 * <p>La <strong>révocation est irréversible</strong> : redonner un accès suppose un nouveau
 * consentement, ce qui laisse une trace distincte plutôt que de réactiver l'ancien. La liste renvoyée
 * conserve les consentements révoqués — la traçabilité exige de pouvoir établir qui avait accès à
 * quoi, et quand.
 */
public class GererConsentements {

    private final DepotConsentements depotConsentements;
    private final ConsulterLesReferentiels referentiels;
    private final ConsentementsParFinalite consentementsParFinalite;
    private final Clock horloge;

    public GererConsentements(DepotConsentements depotConsentements, ConsulterLesReferentiels referentiels,
                              ConsentementsParFinalite consentementsParFinalite, Clock horloge) {
        this.depotConsentements = depotConsentements;
        this.referentiels = referentiels;
        this.consentementsParFinalite = consentementsParFinalite;
        this.horloge = horloge;
    }

    /** {@code typeBeneficiaire} : identifiant d'une valeur active du référentiel « type-de-beneficiaire ». */
    public record CommandeOctroi(IdentifiantUsager usager, String beneficiaire,
                                 UUID typeBeneficiaire, PorteeConsentement portee) {
    }

    public record VueConsentement(String identifiant, String beneficiaire, String typeBeneficiaire,
                                  boolean consultationMesures, boolean saisieMesures,
                                  boolean receptionNotifications, Instant accordeA,
                                  String recueilliPar, Instant revoqueA, String motifRevocation,
                                  boolean actif) {
    }

    @Journalise(ActeJournalise.ACCORDER_CONSENTEMENT)
    public UUID accorder(ContexteAutorisation contexte, CommandeOctroi commande) {
        contexte.exigerPermission("usager.consentements.gerer",
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);

        // Le type est lu dans le référentiel de l'établissement après le contrôle d'accès : un refus
        // ne dit rien de ses valeurs. Un type désactivé ne s'accorde plus; un consentement déjà
        // accordé sous lui le garde.
        ValeurDeReferentiel type = referentiels.exigerActive(contexte.etablissement(),
                Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, commande.typeBeneficiaire());
        exigerLaFinaliteDesPartenaires(contexte, commande.usager(), type);
        Consentement consentement = Consentement.accorder(
                commande.usager(),
                contexte.etablissement(),
                new Consentement.Beneficiaire(commande.beneficiaire(), type.id(), commande.portee()),
                horloge.instant(),
                contexte.identifiantUtilisateur());

        depotConsentements.enregistrer(consentement);
        return consentement.identifiant();
    }

    /**
     * Ouvrir le dossier au personnel d'un milieu de vie (RI, RPA…) le partage avec un partenaire du
     * réseau : l'usager doit consentir à la finalité qui encadre ce partage (critère 16.18 du Devis,
     * ADR-0028). Le consentement nominatif reste exigé en plus — la finalité dit si l'usager accepte
     * le partage avec des partenaires, le consentement dit avec qui, et pour faire quoi. Un proche
     * aidant n'est pas un partenaire : son accès ne relève que du consentement nominatif.
     */
    private void exigerLaFinaliteDesPartenaires(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                ValeurDeReferentiel type) {
        boolean estUnPartenaire = type.attribut(Consentement.TITRE_DU_CORRESPONDANT)
                .filter(Consentement.TITRE_MILIEU_DE_VIE::equals).isPresent();
        if (estUnPartenaire) {
            consentementsParFinalite.exiger(contexte.etablissement(), usager, TraitementSoumisAuConsentement.PARTENAIRES);
        }
    }

    @Journalise(ActeJournalise.REVOQUER_CONSENTEMENT)
    /**
     * Révoque un consentement.
     *
     * <p>Deux titres l'autorisent, et le second est celui qui compte : l'équipe, qui recueille et
     * retire au nom de l'usager ; et <strong>l'usager lui-même, sur son propre dossier</strong>.
     *
     * <p>La section 10.5 de l'avis exige que le consentement soit révocable. Un consentement qui ne
     * pourrait être retiré qu'en téléphonant à l'établissement pendant les heures ouvrables ne l'est
     * pas vraiment — la révocabilité qu'on décrit dans un document n'est réelle que si le geste est
     * à portée de la personne concernée, au moment où elle le décide.
     */
    public void revoquer(ContexteAutorisation contexte, UUID identifiant, String motif) {
        Consentement consentement = depotConsentements.parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.consentement.consentement-introuvable",
                        "Consentement introuvable."));
        contexte.exigerMemeEtablissement(consentement.etablissement());

        boolean estLEquipe = contexte.possedePermission("usager.consentements.gerer",
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);
        boolean estLUsagerConcerne = contexte.possede(Role.ROLE_TS_USAGER)
                && contexte.identifiantUtilisateur().equals(consentement.usager().toString());

        if (!estLEquipe && !estLUsagerConcerne) {
            throw new ca.vinaitsolution.telesoin.domain.partage.AccesRefuse(
                    "Seuls l'équipe clinique et l'usager concerné peuvent retirer un accès à ce "
                            + "dossier.");
        }

        consentement.revoquer(motif, horloge.instant());
        depotConsentements.enregistrer(consentement);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_CONSENTEMENTS)
    public List<VueConsentement> lister(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("usager.consentements.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION);
        Instant maintenant = horloge.instant();
        // Chargé une fois pour la liste; un type désactivé depuis l'octroi se relit avec son libellé.
        Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(contexte.etablissement(),
                Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE);

        return depotConsentements.deLUsager(contexte, usager).stream()
                .map(consentement -> new VueConsentement(
                        consentement.identifiant().toString(),
                        consentement.beneficiaire(),
                        types.apply(consentement.typeBeneficiaire()).libelles().francais(),
                        consentement.portee().consultationMesures(),
                        consentement.portee().saisieMesures(),
                        consentement.portee().receptionNotifications(),
                        consentement.accordeA(),
                        consentement.recueilliPar(),
                        consentement.revoqueA().orElse(null),
                        consentement.motifRevocation().orElse(null),
                        consentement.estActifA(maintenant)))
                .toList();
    }
}
