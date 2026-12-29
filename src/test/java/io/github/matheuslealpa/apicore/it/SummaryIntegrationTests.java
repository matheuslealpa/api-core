package io.github.matheuslealpa.apicore.it;

import java.util.Set;

import io.github.matheuslealpa.apicore.it.Product.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.threads.virtual.enabled=false", "api-core.summary.max-groups=3"})
@AutoConfigureMockMvc
class SummaryIntegrationTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    ProductRepository repository;

    @BeforeEach
    void seed() {
        repository.deleteAll();
        salvar("teclado", 100, Status.ACTIVE);
        salvar("teclado", 50, Status.ACTIVE);
        salvar("mouse", 30, Status.SUSPENDED);
        salvar("mouse", 20, null);
    }

    @Test
    void semCamposRetornaSoOTotal() throws Exception {
        mvc.perform(get("/summarized/summary").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"total\":4}", JsonCompareMode.STRICT));
    }

    @Test
    void calculaAgregadosEGruposIndependentes() throws Exception {
        mvc.perform(get("/summarized/summary").with(jwt())
                        .param("groupBy", "status", "name").param("sum", "price").param("avg", "price")
                        .param("min", "price,name").param("max", "price"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "total": 4,
                          "groups": {
                            "status": {"ACTIVE": 2, "SUSPENDED": 1, "null": 1},
                            "name": {"teclado": 2, "mouse": 2}
                          },
                          "sum": {"price": 200},
                          "avg": {"price": 50.0},
                          "min": {"price": 20, "name": "mouse"},
                          "max": {"price": 100}
                        }""", JsonCompareMode.STRICT));
    }

    @Test
    void aplicaOFiltroDaLista() throws Exception {
        mvc.perform(get("/summarized/summary").with(jwt())
                        .param("filter", "name==teclado;price=gt=60").param("groupBy", "status").param("sum", "price"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.groups.status", aMapWithSize(1)))
                .andExpect(jsonPath("$.groups.status.ACTIVE").value(1))
                .andExpect(jsonPath("$.sum.price").value(100));
    }

    @Test
    void nadaEncontradoSomaZeroEMediaNula() throws Exception {
        mvc.perform(get("/summarized/summary").with(jwt()).param("filter", "name==nada")
                        .param("groupBy", "status").param("sum", "price").param("avg", "price")
                        .param("min", "createdAt"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"total": 0, "groups": {"status": {}}, "sum": {"price": 0}, "avg": {"price": null},
                         "min": {"createdAt": null}}""", JsonCompareMode.STRICT));
    }

    @Test
    void somaNaoEstouraOTipoDoCampo() throws Exception {
        salvar("caro", 2_000_000_000, null);
        salvar("caro", 2_000_000_000, null);

        mvc.perform(get("/summarized/summary").with(jwt()).param("filter", "name==caro").param("sum", "price"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sum.price").value(4_000_000_000L));
    }

    @Test
    void grupoNuloSomaComOTextoNull() throws Exception {
        salvar("null", 1, null);
        salvar(null, 1, null);

        mvc.perform(get("/summarized/summary").with(jwt()).param("filter", "price==1").param("groupBy", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups.name.null").value(2));
    }

    @Test
    void gruposAcimaDoLimiteRetornam400() throws Exception {
        salvar("a", 1, null);
        mvc.perform(get("/summarized/summary").with(jwt()).param("groupBy", "name")).andExpect(status().isOk());

        salvar("b", 1, null);
        mvc.perform(get("/summarized/summary").with(jwt()).param("groupBy", "name"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.property").value("name"));
    }

    // Outside the whitelist (even when filterable), unknown, not numeric, a collection, or a type without order.
    @ParameterizedTest
    @CsvSource({"groupBy, price", "groupBy, sku", "avg, nada", "sum, name", "max, tags", "min, id"})
    void campoInvalidoRetorna400(String param, String field) throws Exception {
        mvc.perform(get("/summarized/summary").with(jwt()).param(param, field))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.property").value(field));
    }

    @Test
    void filtroForaDaWhitelistRetorna400() throws Exception {
        mvc.perform(get("/summarized/summary").with(jwt()).param("filter", "sku==x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.property").value("sku"));
    }

    @Test
    void distinctNaoMultiplicaASoma() throws Exception {
        repository.save(Product.builder().name("tags").price(7).tags(Set.of("x", "y")).build());

        mvc.perform(get("/products-stats").with(jwt()).param("filter", "tags=in=(x,y)").param("sum", "price"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.sum.price").value(7));
    }

    @Test
    void controllerComumSemAnotacaoNaoLiberaCampos() throws Exception {
        mvc.perform(get("/products-stats-closed").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4));
        mvc.perform(get("/products-stats-closed").with(jwt()).param("sum", "price"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.property").value("price"));
    }

    @Test
    void semOptInARotaContinuaSendoABuscaPorId() throws Exception {
        mvc.perform(get("/catalog/summary").with(jwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Failed to convert 'id' with value: 'summary'"));
        mvc.perform(get("/own-summary/summary").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("application"));
    }

    @Test
    void respeitaRegrasDeAcesso() throws Exception {
        mvc.perform(get("/summarized/summary")).andExpect(status().isUnauthorized());
        mvc.perform(get("/summarized-admin/summary").with(jwt())).andExpect(status().isForbidden());
        mvc.perform(get("/summarized-admin/summary")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.sum").doesNotHaveJsonPath());
    }

    private void salvar(String name, int price, Status status) {
        repository.save(Product.builder().name(name).price(price).status(status).build());
    }
}
