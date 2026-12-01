package br.com.exemplo.securityapi.carro;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class CarroService {
    private final CarroRepository repository;

    public CarroService(CarroRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<CarroResponse> listar() {
        return repository.findAll(Sort.by("id")).stream().map(CarroResponse::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CarroResponse buscar(Long id) {
        return CarroResponse.toResponse(encontrar(id));
    }

    public CarroResponse cadastrar(CarroRequest dados) {
        return CarroResponse.toResponse(repository.save(new Carro(dados)));
    }

    public CarroResponse atualizar(Long id, CarroRequest dados) {
        Carro carro = encontrar(id);
        carro.atualizar(dados);
        return CarroResponse.toResponse(carro);
    }

    public void excluir(Long id) {
        repository.delete(encontrar(id));
    }

    private Carro encontrar(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Carro não encontrado."));
    }
}
