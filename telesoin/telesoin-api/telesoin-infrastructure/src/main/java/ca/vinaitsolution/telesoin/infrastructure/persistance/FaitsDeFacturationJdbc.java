package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ce qu'il faut pour rapprocher une facture de prestataire (critère 9.1, ADR-0067, Liquibase 111), lu en SQL : les
 * usagers par NAM, les services par code (ou code externe), les services couverts par les ententes et leurs tarifs,
 * les mandats du prestataire, les services réalisés — la version en vigueur, première ou correction approuvée, et qui
 * les a rendus (US-616) —, et les lignes déjà facturées par ce prestataire.
 */
@Repository
public class FaitsDeFacturationJdbc implements FaitsDeFacturation, ServicesConnus {

    /*
     * Qui a rendu le service (US-616) : le prestataire qui facture si la déclaration qu'il a faite y est rattachée, ou
     * si un compte qui lui était rattaché à la première confirmation l'a rendu — son auteur, quand le mécanisme est
     * celui de la personne qui rend le service, ou un participant assigné à l'occurrence. La première version dit qui
     * a rendu le service; une correction approuvée en change le contenu, pas l'auteur de la prestation.
     */
    private static final String REALISES = """
            select distinct on (v.service_rendu_id) v.usager_id, v.service_valeur_id, v.nature, v.debut,
                   v.duree_minutes,
                   exists (select 1 from service_declare_rattache r
                           join service_declare_partenaire d on d.identifiant = r.service_id
                           where r.service_rendu_id = v.service_rendu_id and d.partenaire_id = :partenaire)
                   or exists (select 1 from service_rendu_version p
                           join service_rendu s on s.identifiant = p.service_rendu_id
                           join partenaire_compte c on c.etablissement = p.etablissement
                                and c.partenaire_id = :partenaire and c.rattache_le <= p.signee_a
                                and (c.retire_le is null or c.retire_le > p.signee_a)
                           where p.service_rendu_id = v.service_rendu_id and p.numero = 1
                             and ((c.compte = p.auteur and p.mecanisme in ('PAR_L_INTERVENANT', 'PAR_LE_PARTENAIRE',
                                     'SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION'))
                                  or c.compte in (select o.intervenant from participant_occurrence o
                                                  where o.occurrence_id = s.occurrence_id))) as par_le_prestataire
            from service_rendu_version v
            left join decision_correction_service d on d.version_id = v.identifiant
            where v.etablissement = :etablissement and v.usager_id in (:usagers)
              and (v.numero = 1 or d.approuvee)
            order by v.service_rendu_id, v.numero desc
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final DepotTarifs tarifs;
    private final DialecteSql dialecte;

    public FaitsDeFacturationJdbc(NamedParameterJdbcTemplate jdbc, DepotTarifs tarifs, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.tarifs = tarifs;
    }

    @Override
    @Transactional(readOnly = true)
    public FaitsDuPrestataire faits(ContexteAutorisation contexte, UUID partenaire, LocalDate du, LocalDate au,
                                    Set<String> nams) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("partenaire", partenaire).addValue("du", du).addValue("au", au);
        Map<String, IdentifiantUsager> usagers = usagers(parametres, nams);
        return new FaitsDuPrestataire(usagers, services(parametres), couvertures(parametres),
                tarifs.duPartenaire(contexte, partenaire), autorisations(parametres),
                realises(parametres, usagers.values(), du, au), dejaFactures(parametres));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> codes(ContexteAutorisation contexte) {
        return Set.copyOf(services(new MapSqlParameterSource("etablissement", contexte.etablissement().code())).keySet());
    }

    private Map<String, IdentifiantUsager> usagers(MapSqlParameterSource parametres, Set<String> nams) {
        Map<String, IdentifiantUsager> usagers = new HashMap<>();
        if (!nams.isEmpty()) {
            jdbc.query("select nam, identifiant from usager where etablissement = :etablissement and nam in (:nams)",
                    new MapSqlParameterSource(parametres.getValues()).addValue("nams", nams), ligne -> {
                        usagers.put(ligne.getString("nam"), new IdentifiantUsager(dialecte.lireUuid(ligne, "identifiant")));
                    });
        }
        return usagers;
    }

    private Map<String, IdentifiantValeur> services(MapSqlParameterSource parametres) {
        Map<String, IdentifiantValeur> services = new HashMap<>();
        jdbc.query("select id, code, code_externe from valeur_referentiel where etablissement = :etablissement "
                + "and type_cle = 'service-offert'", parametres, ligne -> {
                    IdentifiantValeur id = new IdentifiantValeur(dialecte.lireUuid(ligne, "id"));
                    services.put(ligne.getString("code"), id);
                    Optional.ofNullable(ligne.getString("code_externe")).ifPresent(externe -> services.put(externe, id));
                });
        return services;
    }

    private List<FaitsDuPrestataire.Couverture> couvertures(MapSqlParameterSource parametres) {
        return jdbc.query("select s.service_valeur_id, e.debut, e.fin from entente_partenaire e "
                        + "join entente_partenaire_service s on s.entente_id = e.identifiant "
                        + "where e.etablissement = :etablissement and e.partenaire_id = :partenaire",
                parametres, (ligne, rang) -> new FaitsDuPrestataire.Couverture(
                        new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")),
                        ligne.getObject("debut", LocalDate.class),
                        Optional.ofNullable(ligne.getObject("fin", LocalDate.class))));
    }

    private List<FaitsDuPrestataire.Autorisation> autorisations(MapSqlParameterSource parametres) {
        return jdbc.query("select usager_id, service_valeur_id, confie_le, termine_le from mandat_partenaire "
                        + "where etablissement = :etablissement and partenaire_id = :partenaire",
                parametres, (ligne, rang) -> new FaitsDuPrestataire.Autorisation(
                        new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                        new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")),
                        ligne.getObject("confie_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        Optional.ofNullable(ligne.getObject("termine_le", LocalDateTime.class))
                                .map(fin -> fin.toInstant(ZoneOffset.UTC))));
    }

    private List<FaitsDuPrestataire.Realise> realises(MapSqlParameterSource parametres,
                                                      java.util.Collection<IdentifiantUsager> usagers, LocalDate du,
                                                      LocalDate au) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        return jdbc.query(REALISES, new MapSqlParameterSource(parametres.getValues()).addValue("usagers",
                usagers.stream().map(IdentifiantUsager::valeur).toList()), (ligne, rang) -> {
                    LocalDateTime debut = ligne.getObject("debut", LocalDateTime.class);
                    String nature = ligne.getString("nature");
                    boolean realise = debut != null && ("REALISE".equals(nature)
                            || "PARTIELLEMENT_REALISE".equals(nature));
                    return realise ? new FaitsDuPrestataire.Realise(
                            new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                            new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")),
                            debut.toLocalDate(), Duration.ofMinutes(ligne.getInt("duree_minutes")),
                            ligne.getBoolean("par_le_prestataire") ? FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE
                                    : FaitsDuPrestataire.RenduPar.UN_AUTRE) : null;
                }).stream().filter(java.util.Objects::nonNull)
                .filter(realise -> !realise.jour().isBefore(du) && !realise.jour().isAfter(au)).toList();
    }

    private Set<String> dejaFactures(MapSqlParameterSource parametres) {
        return new HashSet<>(jdbc.query("select l.nam, l.jour, l.service from ligne_de_facture l "
                        + "join facture_de_prestataire f on f.identifiant = l.facture_id "
                        + "where f.etablissement = :etablissement and f.partenaire_id = :partenaire",
                parametres, (ligne, rang) -> ligne.getString("nam") + "|" + ligne.getObject("jour", LocalDate.class)
                        + "|" + ligne.getString("service")));
    }
}
