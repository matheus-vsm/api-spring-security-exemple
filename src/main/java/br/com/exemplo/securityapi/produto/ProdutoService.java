package br.com.exemplo.securityapi.produto;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class ProdutoService {
    private final ProdutoRepository repository;

    public ProdutoService(ProdutoRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ProdutoResponse> listar() {
        return repository.findAll(Sort.by("id")).stream().map(ProdutoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public ProdutoResponse buscar(Long id) {
        return ProdutoResponse.de(encontrar(id));
    }

    public ProdutoResponse cadastrar(ProdutoRequest dados) {
        return ProdutoResponse.de(repository.save(new Produto(dados)));
    }

    public ProdutoResponse atualizar(Long id, ProdutoRequest dados) {
        Produto produto = encontrar(id);
        produto.atualizar(dados);
        return ProdutoResponse.de(produto);
    }

    public void excluir(Long id) {
        repository.delete(encontrar(id));
    }

    private Produto encontrar(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado."));
    }
}
