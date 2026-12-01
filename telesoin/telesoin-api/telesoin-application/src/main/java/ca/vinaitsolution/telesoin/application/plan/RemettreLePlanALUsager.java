package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Remettre un plan d'intervention à l'usager (Devis 4.2, addenda 1 Q19; ADR-0179) : « en format électronique ou
 * imprimable », sans espace usager. Le plan se remet par défaut dans sa version en vigueur, ou dans la version qu'on
 * désigne, et le document dit la situation de cette version ce jour-là.
 *
 * <p>Qui peut lire le plan peut le remettre : la remise ne montre rien que la lecture ne montre déjà, et elle est
 * journalisée comme une extraction du dossier — elle reste donc permise sur un dossier archivé (ADR-0092). Les textes
 * saisis par les intervenants sont remis tels qu'ils ont été écrits; la langue choisie traduit le document autour
 * d'eux.
 */
public class RemettreLePlanALUsager {

    private static final String CONSULTER = "dossier-sante.plans.consulter";

    private final AccesAuxPlans acces;
    private final CalendrierDesEtablissements calendrier;
    private final RedactionDuPlanRemis redaction;

    public RemettreLePlanALUsager(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                                  CalendrierDesEtablissements calendrier, RedactionDuPlanRemis redaction) {
        this.acces = new AccesAuxPlans(dependances, portee, calendrier);
        this.calendrier = calendrier;
        this.redaction = redaction;
    }

    /**
     * La demande de remise.
     *
     * @param version le numéro de la version à remettre; {@code null} pour la version en vigueur
     * @param langue  la langue du document; {@code null} pour le français
     */
    public record Demande(Integer version, String langue) {
    }

    /** Le plan remis : le document, et le nom sous lequel l'enregistrer — sans le nom de l'usager. */
    public record PlanRemis(String nomDuFichier, RedactionDuPlanRemis.Document document) {
    }

    @Journalise(ActeJournalise.EXPORTER_LE_PLAN_REMIS_A_L_USAGER)
    public PlanRemis remettre(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan,
                              Demande demande) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        Usager destinataire = acces.exigerLUsager(contexte, CONSULTER, usager);
        PlanDIntervention lu = acces.plan(contexte, usager, plan);
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        VersionDuPlan version = lu.versionARemettre(Optional.ofNullable(demande.version()), aujourdHui);
        LangueDeLibelle langue = langue(demande.langue());
        PlanARemettre aRemettre = new PlanARemettre(
                new PlanARemettre.Destinataire(destinataire.nom(), destinataire.prenom(),
                        destinataire.dateDeNaissance()),
                new PlanARemettre.Designation(contexte.etablissement().code(), libelleDuType(contexte, lu, langue),
                        lu.entete().designation().titre()),
                acces.lecture(contexte, usager).version(lu, version), lu.situation(version, aujourdHui),
                new PlanARemettre.Remise(langue, ZonedDateTime.now(calendrier.horlogeDe(contexte.etablissement())),
                        contexte.identifiantUtilisateur()));
        return new PlanRemis("plan-d-intervention-v%d.pdf".formatted(version.numero()), redaction.rediger(aRemettre));
    }

    /** La langue demandée, le français à défaut; une langue dans laquelle le document ne se rédige pas est refusée. */
    private LangueDeLibelle langue(String demandee) {
        LangueDeLibelle langue = LangueDeLibelle.depuisEtiquette(demandee);
        if (!redaction.langues().contains(langue)) {
            throw new RegleMetierViolee("refus.application.plan.langue-de-remise",
                    "Le plan ne se remet pas en « {{langue}} » : choisissez l'une des langues offertes.",
                    ParametreDeRefus.texte("langue", langue.code()));
        }
        return langue;
    }

    /** Le type du plan dans la langue de la remise; l'anglais manquant retombe sur le français. */
    private String libelleDuType(ContexteAutorisation contexte, PlanDIntervention plan, LangueDeLibelle langue) {
        return acces.types(contexte).valeur(plan.entete().designation().type()).libelles().dans(langue.code());
    }
}
