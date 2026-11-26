package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Consignes ou interventions requises pour une prestation sécuritaire (critère 3.5 du Devis,
 * ADR-0026) : les consigner, les retirer avec motif, et les lire.
 *
 * <p>La lecture des consignes <em>en vigueur</em> d'un ensemble d'usagers ({@link #enVigueurPour})
 * est celle que l'agenda, la route et l'application mobile consommeront : une seule interrogation pour
 * une journée de visites, au jour du calendrier de l'établissement.
 */
public class GererLesConsignesDeSecurite {

    private static final List<String> CATEGORIES = List.of(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE);

    private final DepotUsagers usagers;
    private final DepotConsignesDeSecurite consignes;
    private final ConsulterLesReferentiels referentiels;
    private final CalendrierDesEtablissements calendrier;
    private final Supplier<UUID> identifiants;

    public GererLesConsignesDeSecurite(DepotUsagers usagers, DepotConsignesDeSecurite consignes,
                                       ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier,
                                       Supplier<UUID> identifiants) {
        this.usagers = usagers;
        this.consignes = consignes;
        this.referentiels = referentiels;
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /** Catégorie, texte, et période de validité — la fin est facultative. */
    public record CommandeConsigne(UUID categorie, String texte, LocalDate debut, LocalDate fin) {
    }

    public record VueConsigne(String identifiant, String usager, VueChoix categorie, String texte, LocalDate debut,
                              LocalDate fin, String auteur, Instant consigneeA, boolean enVigueur, boolean retiree,
                              String retireePar, Instant retireeA, String motifDeRetrait) {
    }

    /** Les consignes en vigueur aujourd'hui pour l'usager : ce que le bandeau met en évidence. */
    @Journalise(ActeJournalise.CONSULTER_LES_CONSIGNES_DE_SECURITE)
    public List<VueConsigne> enVigueur(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return enVigueurPour(contexte, List.of(usager)).getOrDefault(usager, List.of());
    }

    /**
     * Les consignes en vigueur aujourd'hui pour chacun de ces usagers, en une interrogation; un usager
     * sans consigne est absent de la table.
     */
    public Map<IdentifiantUsager, List<VueConsigne>> enVigueurPour(ContexteAutorisation contexte,
                                                                   Collection<IdentifiantUsager> lesUsagers) {
        exigerLaConsultation(contexte);
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        ValeursDeLaFiche categories = ValeursDeLaFiche.charger(referentiels, contexte.etablissement(), CATEGORIES);
        return consignes.enVigueurPour(contexte, lesUsagers, aujourdHui).stream()
                .map(consigne -> vue(consigne, categories, aujourdHui))
                .collect(Collectors.groupingBy(vue -> IdentifiantUsager.de(vue.usager())));
    }

    /** Toutes les consignes de l'usager, retirées et échues comprises : l'historique des risques. */
    @Journalise(ActeJournalise.CONSULTER_LES_CONSIGNES_DE_SECURITE)
    public List<VueConsigne> toutes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaConsultation(contexte);
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        ValeursDeLaFiche categories = ValeursDeLaFiche.charger(referentiels, contexte.etablissement(), CATEGORIES);
        return consignes.deLUsager(contexte, usager).stream()
                .map(consigne -> vue(consigne, categories, aujourdHui)).toList();
    }

    @Journalise(ActeJournalise.CONSIGNER_UNE_CONSIGNE_DE_SECURITE)
    public VueConsigne consigner(ContexteAutorisation contexte, IdentifiantUsager usager, CommandeConsigne commande) {
        exigerLaGestion(contexte);
        existant(contexte, usager);
        referentiels.exigerActive(contexte.etablissement(), ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE,
                commande.categorie());
        ConsigneDeSecurite consigne = new ConsigneDeSecurite(identifiants.get(), usager, contexte.etablissement(),
                new IdentifiantValeur(commande.categorie()), commande.texte(), commande.debut(),
                Optional.ofNullable(commande.fin()), contexte.identifiantUtilisateur(), maintenant(contexte),
                Optional.empty());
        consignes.ajouter(consigne);
        return vue(consigne, ValeursDeLaFiche.charger(referentiels, contexte.etablissement(), CATEGORIES),
                calendrier.aujourdHui(contexte.etablissement()));
    }

    /** Retire une consigne, avec son motif; elle reste lisible parmi toutes les consignes de l'usager. */
    @Journalise(ActeJournalise.RETIRER_UNE_CONSIGNE_DE_SECURITE)
    public void retirer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID consigne, String motif) {
        exigerLaGestion(contexte);
        ConsigneDeSecurite trouvee = consignes.parIdentifiant(contexte, usager, consigne)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.aucune-consigne-numero-usager",
                        "Aucune consigne de ce numéro pour cet usager."));
        consignes.retirer(trouvee.retirer(motif, contexte.identifiantUtilisateur(), maintenant(contexte)));
    }

    private void existant(ContexteAutorisation contexte, IdentifiantUsager usager) {
        usagers.parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                        "Aucune fiche pour cet usager."));
    }

    private Instant maintenant(ContexteAutorisation contexte) {
        return calendrier.horlogeDe(contexte.etablissement()).instant();
    }

    private static VueConsigne vue(ConsigneDeSecurite consigne, ValeursDeLaFiche categories, LocalDate aujourdHui) {
        Optional<ConsigneDeSecurite.Retrait> retrait = consigne.retrait();
        return new VueConsigne(consigne.identifiant().toString(), consigne.usager().toString(),
                categories.choix(consigne.categorie()), consigne.texte(), consigne.debut(), consigne.fin().orElse(null),
                consigne.auteur(), consigne.consigneeA(), consigne.estEnVigueurLe(aujourdHui), consigne.estRetiree(),
                retrait.map(ConsigneDeSecurite.Retrait::par).orElse(null),
                retrait.map(ConsigneDeSecurite.Retrait::le).orElse(null),
                retrait.map(ConsigneDeSecurite.Retrait::motif).orElse(null));
    }

    private static void exigerLaConsultation(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.consignes.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PILOTAGE);
    }

    private static void exigerLaGestion(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.consignes.gerer", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }
}
