package ca.vinaitsolution.telesoin.application.charge;

import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDIntervenant;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeCas;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeProgramme;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeTerritoire;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueValeur;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.ChargeDeLIntervenant;
import ca.vinaitsolution.telesoin.domain.charge.ChargeDuLieu;
import ca.vinaitsolution.telesoin.domain.charge.ReferentielsDesCharges;
import ca.vinaitsolution.telesoin.domain.charge.RepartitionDesCas;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * La charge de cas, aujourd'hui (critère 5.10 du Devis, ADR-0045) : par intervenant, ses usagers attribués
 * comparés à la charge de cas cible qui vaut à son port d'attache (ADR-0024); par territoire de résidence puis
 * par programme, les usagers rattachés, ceux qui ont un intervenant et la capacité des intervenants attachés.
 * Les filtres de territoire et de programme portent sur l'usager.
 */
public class ConsulterLaChargeDeCas {

    private final AccesAuxCharges acces;

    public ConsulterLaChargeDeCas(SourcesDesCharges sources) {
        this.acces = new AccesAuxCharges(sources);
    }

    /** Ce que le calcul partage d'une étape à l'autre, lu une fois. */
    private record Lecture(ContexteAutorisation contexte, Map<IdentifiantUsager, RattachementDeLUsager> rattachements,
                           RepartitionDesCas toutes, RepartitionDesCas retenues, CiblesDesIntervenants cibles,
                           String territoire, Optional<IdentifiantValeur> programme) {

        Optional<String> residence(IdentifiantUsager usager) {
            return Optional.ofNullable(rattachements.get(usager)).flatMap(RattachementDeLUsager::territoire);
        }

        boolean releve(IdentifiantUsager usager, IdentifiantValeur programmeVise) {
            return Optional.ofNullable(rattachements.get(usager))
                    .filter(rattachement -> rattachement.programmes().contains(programmeVise)).isPresent();
        }
    }

    @Journalise(ActeJournalise.CONSULTER_LA_CHARGE_DE_CAS)
    public VueChargeDeCas consulter(ContexteAutorisation contexte, String territoire, UUID programme) {
        AccesAuxCharges.exigerLesCas(contexte);
        Lecture lecture = lire(contexte, territoire == null || territoire.isBlank() ? null
                : territoire.strip().toUpperCase(), Optional.ofNullable(programme).map(IdentifiantValeur::new));
        Referentiel programmes = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLOrganisation.PROGRAMME);
        Referentiel roles = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDesCharges.ROLE);
        List<Territoire> territoires = acces.sources().ailleurs().organisation().territoires(contexte);
        return new VueChargeDeCas(lecture.cibles().jour(), lecture.territoire(), programme == null ? null
                : programme.toString(), territoires.stream().map(lieu -> new VueValeur(lieu.code(), lieu.libelle()))
                .toList(), choix(programmes), choix(roles), intervenants(lecture),
                parTerritoire(lecture, territoires, programmes));
    }

    private Lecture lire(ContexteAutorisation contexte, String territoire, Optional<IdentifiantValeur> programme) {
        CiblesDesIntervenants cibles = new CiblesDesIntervenants(acces, contexte);
        List<AttributionDeCas> actives = acces.sources().attributions().activesLe(contexte, cibles.jour()).stream()
                .filter(attribution -> acces.couvreLIntervenant(contexte, AccesAuxCharges.CAS,
                        attribution.intervenant())).toList();
        Map<IdentifiantUsager, RattachementDeLUsager> rattachements = acces.sources().ailleurs().rattachements()
                .deCes(contexte, actives.stream().map(AttributionDeCas::usager).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(RattachementDeLUsager::usager, Function.identity()));
        Lecture sansFiltre = new Lecture(contexte, rattachements, RepartitionDesCas.de(actives), null, cibles,
                territoire, programme);
        Predicate<AttributionDeCas> retenue = attribution -> (territoire == null
                || sansFiltre.residence(attribution.usager()).filter(territoire::equals).isPresent())
                && programme.map(vise -> sansFiltre.releve(attribution.usager(), vise)).orElse(true);
        return new Lecture(contexte, rattachements, sansFiltre.toutes(),
                RepartitionDesCas.de(actives.stream().filter(retenue).toList()), cibles, territoire, programme);
    }

    /**
     * Les membres des équipes de sa portée et tous ceux qui ont des usagers attribués; avec un filtre, seuls ceux
     * qui ont des usagers retenus ou leur port d'attache dans le territoire visé.
     */
    private List<VueChargeDIntervenant> intervenants(Lecture lecture) {
        Set<String> candidats = new TreeSet<>(acces.membresCouverts(lecture.contexte(), AccesAuxCharges.CAS));
        candidats.addAll(lecture.toutes().intervenants());
        boolean filtre = lecture.territoire() != null || lecture.programme().isPresent();
        return candidats.stream().map(intervenant -> {
            CiblesDesIntervenants.Cible cible = lecture.cibles().de(intervenant);
            long retenus = lecture.retenues().usagersDe(intervenant).size();
            boolean garde = !filtre || retenus > 0 || cible.territoire().filter(code -> code.equals(
                    lecture.territoire())).isPresent();
            return garde ? VueChargeDIntervenant.de(new ChargeDeLIntervenant(intervenant,
                    lecture.toutes().usagersDe(intervenant).size(), cible.valeur()), cible.unite()
                    .map(unite -> unite.libelle()).orElse(null), retenus, cible.provenance()) : null;
        }).filter(java.util.Objects::nonNull).toList();
    }

    private List<VueChargeDeTerritoire> parTerritoire(Lecture lecture, List<Territoire> territoires,
                                                      Referentiel programmes) {
        Map<String, Long> rattaches = acces.sources().ailleurs().rattachements()
                .usagersParTerritoire(lecture.contexte());
        Map<String, Map<IdentifiantValeur, Long>> parProgramme = acces.sources().ailleurs().rattachements()
                .usagersParTerritoireEtProgramme(lecture.contexte());
        return territoires.stream().filter(lieu -> lecture.territoire() == null
                        || lieu.code().equals(lecture.territoire()))
                .map(lieu -> territoire(lecture, lieu, lecture.programme()
                        .map(vise -> parProgramme.getOrDefault(lieu.code(), Map.of()).getOrDefault(vise, 0L))
                        .orElseGet(() -> rattaches.getOrDefault(lieu.code(), 0L)),
                        programmes(lecture, lieu.code(), parProgramme.getOrDefault(lieu.code(), Map.of()), programmes)))
                .toList();
    }

    private static VueChargeDeTerritoire territoire(Lecture lecture, Territoire lieu, long rattaches,
                                                    List<VueChargeDeProgramme> programmes) {
        List<CiblesDesIntervenants.Cible> attaches = lecture.cibles().attachesAuTerritoire(lieu.code()).stream()
                .map(lecture.cibles()::de).toList();
        long capacite = attaches.stream().mapToLong(CiblesDesIntervenants.Cible::valeur).sum();
        boolean partielle = attaches.stream().anyMatch(cible -> cible.valeur() == 0);
        long attribues = residents(lecture, lecture.retenues().usagers(), lieu.code()).size();
        return VueChargeDeTerritoire.de(lieu.libelle(), new ChargeDuLieu(lieu.code(), rattaches, attribues, capacite,
                partielle), programmes);
    }

    private static List<VueChargeDeProgramme> programmes(Lecture lecture, String territoire,
                                                         Map<IdentifiantValeur, Long> rattaches,
                                                         Referentiel programmes) {
        Set<IdentifiantUsager> residents = residents(lecture, lecture.retenues().usagers(), territoire);
        return rattaches.entrySet().stream()
                .filter(entree -> lecture.programme().map(entree.getKey()::equals).orElse(true))
                .map(entree -> VueChargeDeProgramme.de(new VueValeur(entree.getKey().valeur().toString(),
                        programmes.valeur(entree.getKey()).libelles().francais()), new ChargeDuLieu(territoire,
                        entree.getValue(), residents.stream().filter(usager -> lecture.releve(usager, entree.getKey()))
                        .count(), 0, false)))
                .sorted(java.util.Comparator.comparing(programme -> programme.programme().libelle()))
                .toList();
    }

    private static Set<IdentifiantUsager> residents(Lecture lecture, Collection<IdentifiantUsager> usagers,
                                                    String territoire) {
        return usagers.stream().filter(usager -> lecture.residence(usager).filter(territoire::equals).isPresent())
                .collect(Collectors.toSet());
    }

    private static List<VueValeur> choix(Referentiel referentiel) {
        return referentiel.proposees(Optional.empty()).stream()
                .map(valeur -> new VueValeur(valeur.id().valeur().toString(), valeur.libelles().francais())).toList();
    }
}
