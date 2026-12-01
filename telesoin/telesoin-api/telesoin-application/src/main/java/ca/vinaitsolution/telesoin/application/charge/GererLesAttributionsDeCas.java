package ca.vinaitsolution.telesoin.application.charge;

import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueAttribution;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueAttributionsDeLUsager;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueValeur;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.ReferentielsDesCharges;
import ca.vinaitsolution.telesoin.domain.charge.RoleAupresDeLUsager;
import ca.vinaitsolution.telesoin.domain.charge.Trace;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Attribuer un usager à un intervenant, terminer l'attribution, lire l'historique de l'usager (critère 5.10 du
 * Devis, ADR-0045). Tout s'ajoute : terminer, c'est ajouter une fin datée et motivée; l'historique de l'usager
 * garde chaque attribution, terminée ou non.
 *
 * <p>L'intervenant doit être membre d'une équipe active de l'établissement — de l'une des siennes si la
 * permission est limitée à l'équipe : on n'attribue pas un usager à un compte qui ne travaille pas ici.
 */
public class GererLesAttributionsDeCas {

    private final AccesAuxCharges acces;

    public GererLesAttributionsDeCas(SourcesDesCharges sources) {
        this.acces = new AccesAuxCharges(sources);
    }

    /**
     * @param usager      l'usager attribué
     * @param intervenant le compte de l'intervenant
     * @param role        le rôle auprès de l'usager (référentiel « role-aupres-de-l-usager »)
     * @param debut       premier jour; par défaut, aujourd'hui
     */
    public record CommandeAttribution(String usager, String intervenant, UUID role, LocalDate debut) {
    }

    /** @param fin jour à compter duquel l'attribution ne vaut plus; par défaut, aujourd'hui */
    public record CommandeFin(LocalDate fin, String motif) {
    }

    @Journalise(ActeJournalise.ATTRIBUER_UN_USAGER_A_UN_INTERVENANT)
    public VueAttributionsDeLUsager attribuer(ContexteAutorisation contexte, CommandeAttribution commande) {
        AccesAuxCharges.exigerLAttribution(contexte);
        Usager usager = usager(contexte, commande.usager());
        String intervenant = commande.intervenant() == null ? null : commande.intervenant().strip();
        if (intervenant == null || !acces.membresCouverts(contexte, AccesAuxCharges.ATTRIBUER).contains(intervenant)) {
            throw new RegleMetierViolee("refus.application.charge.choisissez-intervenant-membre-equipe-active-votre-portee",
                    "Choisissez un intervenant membre d'une équipe active de votre portée.");
        }
        ValeurDeReferentiel role = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDesCharges.ROLE, commande.role());
        Clock horloge = acces.horloge(contexte);
        LocalDate aujourdHui = LocalDate.now(horloge);
        AttributionDeCas attribution = AttributionDeCas.attribuer(acces.nouvelIdentifiant(), contexte.etablissement(),
                new AttributionDeCas.Attribution(usager.identifiant(), intervenant, new RoleAupresDeLUsager(role.id(),
                        role.attributVrai(ReferentielsDesCharges.ATTRIBUT_EXCLUSIF)),
                        commande.debut() == null ? aujourdHui : commande.debut(),
                        new Trace(contexte.identifiantUtilisateur(), horloge.instant())), aujourdHui);
        attribution.exigerCompatibleAvec(acces.sources().attributions().deLUsager(contexte, usager.identifiant()));
        acces.sources().attributions().attribuer(attribution);
        return historique(contexte, usager);
    }

    @Journalise(ActeJournalise.TERMINER_UNE_ATTRIBUTION_DE_CAS)
    public VueAttributionsDeLUsager terminer(ContexteAutorisation contexte, String identifiant, CommandeFin commande) {
        AccesAuxCharges.exigerLAttribution(contexte);
        AttributionDeCas attribution = acces.sources().attributions()
                .parIdentifiant(contexte, AccesAuxCharges.cle(identifiant, "Attribution"))
                .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()))
                .filter(trouvee -> acces.couvreLIntervenant(contexte, AccesAuxCharges.ATTRIBUER, trouvee.intervenant()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.charge.attribution-introuvable",
                        "Attribution introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        Clock horloge = acces.horloge(contexte);
        LocalDate aujourdHui = LocalDate.now(horloge);
        AttributionDeCas terminee = attribution.terminer(new AttributionDeCas.Fin(commande.fin() == null ? aujourdHui
                : commande.fin(), commande.motif(), new Trace(contexte.identifiantUtilisateur(), horloge.instant())),
                aujourdHui);
        acces.sources().attributions().terminer(terminee);
        return historique(contexte, usager(contexte, attribution.usager().valeur().toString()));
    }

    @Journalise(ActeJournalise.CONSULTER_LES_ATTRIBUTIONS_D_UN_USAGER)
    public VueAttributionsDeLUsager deLUsager(ContexteAutorisation contexte, String usager) {
        AccesAuxCharges.exigerLesCas(contexte);
        return historique(contexte, usager(contexte, usager));
    }

    private Usager usager(ContexteAutorisation contexte, String identifiant) {
        IdentifiantUsager cle = new IdentifiantUsager(AccesAuxCharges.cle(identifiant, "Usager"));
        return acces.sources().ailleurs().usagers().parIdentifiant(contexte, cle)
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.charge.usager-introuvable",
                        "Usager introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    private VueAttributionsDeLUsager historique(ContexteAutorisation contexte, Usager usager) {
        LocalDate aujourdHui = LocalDate.now(acces.horloge(contexte));
        Referentiel roles = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDesCharges.ROLE);
        List<VueAttribution> attributions = acces.sources().attributions().deLUsager(contexte, usager.identifiant())
                .stream().sorted(Comparator.comparing(AttributionDeCas::debut).reversed())
                .map(attribution -> vue(attribution, roles.valeur(attribution.role().valeur()), aujourdHui)).toList();
        return new VueAttributionsDeLUsager(usager.identifiant().valeur().toString(), usager.nomAffichage(),
                aujourdHui, roles.proposees(Optional.empty()).stream()
                .map(valeur -> new VueValeur(valeur.id().valeur().toString(), valeur.libelles().francais())).toList(),
                attributions);
    }

    private static VueAttribution vue(AttributionDeCas attribution, ValeurDeReferentiel role, LocalDate aujourdHui) {
        Optional<AttributionDeCas.Fin> fin = attribution.fin();
        return new VueAttribution(attribution.identifiant().toString(), attribution.usager().valeur().toString(),
                attribution.intervenant(), new VueValeur(role.id().valeur().toString(), role.libelles().francais()),
                attribution.role().exclusif(), attribution.debut(), attribution.attribuee().par(),
                attribution.attribuee().le().toString(), fin.map(AttributionDeCas.Fin::le).orElse(null),
                fin.map(AttributionDeCas.Fin::motif).orElse(null),
                fin.map(terminee -> terminee.terminee().par()).orElse(null), attribution.estActiveLe(aujourdHui));
    }
}
