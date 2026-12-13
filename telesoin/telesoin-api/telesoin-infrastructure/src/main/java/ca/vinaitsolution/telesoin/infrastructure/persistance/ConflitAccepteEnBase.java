package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.EcartALaRegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeTravail;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * La nature, la gravité et la preuve d'un conflit accepté, telles que les gardent {@code avertissement_accepte}
 * (Liquibase 086, 098, 225 à 227) et {@code conflit_accepte_au_deplacement} (Liquibase 241) : périodes, compétences et
 * écarts séparés par des points-virgules, consignes une par ligne — leur texte peut contenir des points-virgules.
 */
@Embeddable
public class ConflitAccepteEnBase {

    private static final String SEPARATEUR = ";";
    private static final String LIGNE = "\n";

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 32, nullable = false)
    private NatureDeConflit nature;

    @Enumerated(EnumType.STRING)
    @Column(name = "gravite", length = 16, nullable = false)
    private GraviteDeConflit gravite;

    @Column(name = "periodes", length = 2000)
    private String periodes;

    @Column(name = "competences", length = 2000)
    private String competences;

    @Column(name = "consignes")
    private String consignes;

    @Column(name = "ecarts", length = 2000)
    private String ecarts;

    protected ConflitAccepteEnBase() {
    }

    static ConflitAccepteEnBase de(Conflit conflit) {
        ConflitAccepteEnBase preuve = new ConflitAccepteEnBase();
        preuve.nature = conflit.nature();
        preuve.gravite = conflit.gravite();
        preuve.periodes = texteOuRien(conflit.periodes().stream()
                .map(periode -> periode.debut() + "/" + periode.fin()).toList(), SEPARATEUR);
        preuve.competences = texteOuRien(conflit.competences().stream()
                .map(competence -> competence.valeur().toString()).sorted().toList(), SEPARATEUR);
        preuve.consignes = texteOuRien(conflit.consignes(), LIGNE);
        preuve.ecarts = texteOuRien(conflit.ecarts().stream().map(ConflitAccepteEnBase::ecartEnBase).toList(),
                SEPARATEUR);
        return preuve;
    }

    /** Le conflit, rendu à l'intervenant qu'il concerne. */
    Conflit versDomaine(String intervenant) {
        return new Conflit(intervenant, nature, gravite, parties(periodes, SEPARATEUR).stream()
                .map(periode -> periode.split("/"))
                .map(bornes -> new Intervalle(Instant.parse(bornes[0]), Instant.parse(bornes[1]))).toList(),
                parties(competences, SEPARATEUR).stream().map(UUID::fromString).map(IdentifiantValeur::new)
                        .collect(Collectors.toSet()),
                parties(consignes, LIGNE), parties(ecarts, SEPARATEUR).stream().map(ConflitAccepteEnBase::ecart)
                        .toList());
    }

    /** « HEURES_PAR_JOUR|480|510|2026-11-24 » : la règle, la limite et le constaté en minutes, le jour (US-583). */
    private static String ecartEnBase(EcartALaRegleDeTravail ecart) {
        return String.join("|", ecart.regle().name(), Long.toString(ecart.limite().toMinutes()),
                Long.toString(ecart.constate().toMinutes()), ecart.jour().toString());
    }

    private static EcartALaRegleDeTravail ecart(String texte) {
        String[] parties = texte.split("\\|");
        return new EcartALaRegleDeTravail(RegleDeTravail.valueOf(parties[0]),
                Duration.ofMinutes(Long.parseLong(parties[1])), Duration.ofMinutes(Long.parseLong(parties[2])),
                LocalDate.parse(parties[3]));
    }

    private static String texteOuRien(List<String> parties, String separateur) {
        return parties.isEmpty() ? null : String.join(separateur, parties);
    }

    private static List<String> parties(String texte, String separateur) {
        return texte == null ? List.of() : Arrays.asList(texte.split(separateur));
    }
}
