package com.ultramega.cabletiers.common.autocrafting.autocrafter;

import com.ultramega.cabletiers.common.TestResource;
import com.ultramega.cabletiers.common.mixin.TaskImplInvoker;

import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.PatternBuilder;
import com.refinedmods.refinedstorage.api.autocrafting.PatternRepositoryImpl;
import com.refinedmods.refinedstorage.api.autocrafting.PatternType;
import com.refinedmods.refinedstorage.api.autocrafting.calculation.CancellationToken;
import com.refinedmods.refinedstorage.api.autocrafting.calculation.CraftingCalculatorImpl;
import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink;
import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSinkId;
import com.refinedmods.refinedstorage.api.autocrafting.task.Task;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskImpl;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskPlan;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskPlanCraftingCalculatorListener;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.core.component.ComponentMapFactory;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.NetworkComponent;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.autocrafting.PatternProvider;
import com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.NetworkImpl;
import com.refinedmods.refinedstorage.api.network.impl.autocrafting.AutocraftingNetworkComponentImpl;
import com.refinedmods.refinedstorage.api.network.impl.energy.EnergyNetworkComponentImpl;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.storage.StorageNetworkComponentImpl;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeType;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.resource.list.MutableResourceList;
import com.refinedmods.refinedstorage.api.resource.list.MutableResourceListImpl;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.StorageImpl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class ExtendedPatternProviderNetworkNodeTest {
    private static final NetworkNodeType TYPE = new NetworkNodeType() {
    };

    private final PatternRepositoryImpl patterns = new PatternRepositoryImpl();
    private final List<PatternProviderNetworkNode> nodes = new ArrayList<>();
    private Network network;
    private StorageNetworkComponent storage;

    @BeforeEach
    void setUp() {
        final ComponentMapFactory<NetworkComponent, Network> factory = new ComponentMapFactory<>();
        factory.addFactory(EnergyNetworkComponent.class, _ -> new EnergyNetworkComponentImpl());
        factory.addFactory(StorageNetworkComponent.class, _ -> new StorageNetworkComponentImpl(MutableResourceListImpl.create()));
        factory.addFactory(AutocraftingNetworkComponent.class, TestAutocraftingNetworkComponent::new);
        this.network = new NetworkImpl(factory);
        this.storage = this.network.getComponent(StorageNetworkComponent.class);
        this.storage.addSource(new StorageImpl());
    }

    @Test
    void shouldImportSubIngredientWhenTaskIsRunningInAnotherAutocrafter() {
        // Arrange
        final PatternProviderNetworkNode other = this.addOtherAutocrafter(pattern(PatternType.INTERNAL, TestResource.B, TestResource.C));
        final Machine machine = new Machine(TestResource.B);
        this.addAutocrafter(ImportMode.IMPORT_REQUESTED_RESOURCES_DEEP, machine, pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B));
        this.insert(TestResource.A, 3);

        // Act
        this.startTask(other, TestResource.C, 3);
        this.step();

        // Assert
        assertThat(this.storage.get(TestResource.C)).isEqualTo(3);
        assertThat(machine.contents.isEmpty()).isTrue();
        assertThat(other.getTasks()).isEmpty();
    }

    @Test
    void shouldNotImportSubIngredientWhenOnlyImportingRequestedResources() {
        // Arrange
        final PatternProviderNetworkNode other = this.addOtherAutocrafter(pattern(PatternType.INTERNAL, TestResource.B, TestResource.C));
        final Machine machine = new Machine(TestResource.B);
        this.addAutocrafter(ImportMode.IMPORT_REQUESTED_RESOURCES, machine, pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B));
        this.insert(TestResource.A, 1);

        // Act
        this.startTask(other, TestResource.C, 1);
        this.step();

        // Assert
        assertThat(machine.contents.get(TestResource.B)).isEqualTo(1);
        assertThat(this.storage.get(TestResource.C)).isZero();
    }

    @Test
    void shouldNotImportOutputOfInsertedPatternThatIsNotBeingCrafted() {
        // Arrange
        final PatternProviderNetworkNode other = this.addOtherAutocrafter(pattern(PatternType.INTERNAL, TestResource.B, TestResource.C));
        final Machine machine = new Machine(TestResource.B);
        machine.contents.add(TestResource.D, 1);
        this.addAutocrafter(
            ImportMode.IMPORT_REQUESTED_RESOURCES_DEEP,
            machine,
            pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B),
            pattern(PatternType.EXTERNAL, TestResource.A, TestResource.D)
        );
        this.insert(TestResource.A, 1);

        // Act
        this.startTask(other, TestResource.C, 1);
        this.step();

        // Assert
        assertThat(this.storage.get(TestResource.C)).isEqualTo(1);
        assertThat(machine.contents.get(TestResource.D)).isEqualTo(1);
    }

    @Test
    void shouldNotImportSubIngredientThatIsCraftedByAnotherAutocrafter() {
        // Arrange
        final PatternProviderNetworkNode other = this.addOtherAutocrafter(
            pattern(PatternType.INTERNAL, TestResource.B, TestResource.C),
            // There is no machine for this one, so it will stay active
            pattern(PatternType.EXTERNAL, TestResource.A, TestResource.D)
        );
        final Machine machine = new Machine(TestResource.B);
        machine.contents.add(TestResource.D, 1);
        this.addAutocrafter(ImportMode.IMPORT_REQUESTED_RESOURCES_DEEP, machine, pattern(PatternType.EXTERNAL, TestResource.D, TestResource.B));
        this.insert(TestResource.A, 1);

        // Act
        this.startTask(other, TestResource.C, 1);
        this.step();

        // Assert
        assertThat(machine.contents.get(TestResource.D)).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(value = ImportMode.class, names = {"IMPORT_REQUESTED_RESOURCES", "IMPORT_REQUESTED_RESOURCES_DEEP"})
    void shouldImportRequestedResourceFromAllAutocraftersWithTheSamePattern(final ImportMode mode) {
        // Arrange
        final Pattern pattern1 = pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B);
        final Pattern pattern2 = pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B);
        final Machine machine1 = new Machine(TestResource.B);
        final Machine machine2 = new Machine(TestResource.B);
        final PatternProviderNetworkNode autocrafter1 = this.addAutocrafter(mode, machine1, pattern1);
        this.addAutocrafter(mode, machine2, pattern2);
        this.insert(TestResource.A, 4);

        // Act
        this.startTask(autocrafter1, TestResource.B, 4);
        this.step();

        // Assert
        assertThat(machine1.iterations).isEqualTo(2);
        assertThat(machine2.iterations).isEqualTo(2);
        assertThat(this.storage.get(TestResource.B)).isEqualTo(4);
        assertThat(autocrafter1.getTasks()).isEmpty();
    }

    @Test
    void shouldStopImportingWhenTaskIsCompleted() {
        // Arrange
        final PatternProviderNetworkNode other = this.addOtherAutocrafter(pattern(PatternType.INTERNAL, TestResource.B, TestResource.C));
        final Machine machine = new Machine(TestResource.B);
        this.addAutocrafter(ImportMode.IMPORT_REQUESTED_RESOURCES_DEEP, machine, pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B));
        this.insert(TestResource.A, 1);
        this.startTask(other, TestResource.C, 1);
        this.step();

        // Act
        machine.contents.add(TestResource.B, 1);
        this.step();

        // Assert
        assertThat(this.storage.get(TestResource.C)).isEqualTo(1);
        assertThat(machine.contents.get(TestResource.B)).isEqualTo(1);
    }

    @Test
    void shouldImportWhenPatternIsInsertedWhileTaskIsRunning() {
        // Arrange
        final Pattern pattern = pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B);
        final PatternProviderNetworkNode other = this.addOtherAutocrafter(
            pattern(PatternType.INTERNAL, TestResource.B, TestResource.C),
            pattern
        );
        final Machine machine = new Machine(TestResource.B);
        final ExtendedPatternProviderNetworkNode autocrafter = this.addAutocrafter(ImportMode.IMPORT_REQUESTED_RESOURCES_DEEP, machine);
        this.insert(TestResource.A, 1);
        this.startTask(other, TestResource.C, 1);
        this.step();
        assertThat(this.storage.get(TestResource.C)).isZero();

        // Act
        final Pattern samePattern = pattern(PatternType.EXTERNAL, TestResource.A, TestResource.B);
        autocrafter.tryUpdatePattern(0, samePattern);
        autocrafter.updatePatternOutputFilter(0, samePattern);
        this.step();

        // Assert
        assertThat(this.storage.get(TestResource.C)).isEqualTo(1);
    }

    private static Pattern pattern(final PatternType type, final ResourceKey input, final ResourceKey output) {
        return PatternBuilder.pattern(type).ingredient(input, 1).output(output, 1).build();
    }

    private void insert(final ResourceKey resource, final long amount) {
        this.storage.insert(resource, amount, Action.EXECUTE, Actor.EMPTY);
    }

    private PatternProviderNetworkNode addOtherAutocrafter(final Pattern... nodePatterns) {
        final PatternProviderNetworkNode node = new PatternProviderNetworkNode(TYPE, 0, 9);
        this.addNode(node, nodePatterns);
        return node;
    }

    private ExtendedPatternProviderNetworkNode addAutocrafter(final ImportMode mode, final Machine machine, final Pattern... nodePatterns) {
        final ExtendedPatternProviderNetworkNode node = new ExtendedPatternProviderNetworkNode(TYPE, 0, 9);
        node.setImportMode(() -> mode);
        node.setSink(machine::insertAll);
        node.setTransferStrategy((filter, actor, _) -> {
            for (final ResourceKey resource : Set.copyOf(machine.contents.getAll())) {
                if (filter.isAllowed(resource)) {
                    final long amount = machine.contents.get(resource);
                    machine.contents.remove(resource, amount);
                    this.storage.insert(resource, amount, Action.EXECUTE, actor);
                }
            }
            return true;
        });
        for (int i = 0; i < nodePatterns.length; ++i) {
            node.updatePatternOutputFilter(i, nodePatterns[i]);
        }
        this.addNode(node, nodePatterns);
        return node;
    }

    private void addNode(final PatternProviderNetworkNode node, final Pattern... nodePatterns) {
        node.setId(ExternalPatternSinkId.create());
        node.setNetwork(this.network);
        node.setActive(true);
        for (int i = 0; i < nodePatterns.length; ++i) {
            node.tryUpdatePattern(i, nodePatterns[i]);
            this.patterns.add(nodePatterns[i], 0);
        }
        this.network.addContainer(() -> node);
        this.nodes.add(node);
    }

    private void startTask(final PatternProviderNetworkNode node, final ResourceKey resource, final long amount) {
        final TaskPlan plan = TaskPlanCraftingCalculatorListener.calculatePlan(
            new CraftingCalculatorImpl(this.patterns, this.storage),
            resource,
            amount,
            CancellationToken.NONE
        ).orElseThrow();
        node.addTask(new TestTask(plan));
    }

    private void step() {
        for (int i = 0; i < 20; ++i) {
            this.nodes.forEach(PatternProviderNetworkNode::doWork);
        }
    }

    private static class Machine {
        private final ResourceKey output;
        private final MutableResourceList contents = MutableResourceListImpl.create();
        private int iterations;

        private Machine(final ResourceKey output) {
            this.output = output;
        }

        private ExternalPatternSink.Result insertAll(final Iterable<ResourceAmount> resources, final Action action) {
            if (action == Action.EXECUTE) {
                resources.forEach(resource -> this.contents.add(this.output, resource.amount()));
                this.iterations++;
            }
            return ExternalPatternSink.Result.ACCEPTED;
        }
    }

    // Does what TaskImplInvoker does in-game
    private static class TestTask extends TaskImpl implements TaskImplInvoker {
        private TestTask(final TaskPlan plan) {
            super(plan, Actor.EMPTY, false);
        }

        @Override
        public Map<Pattern, ?> cabletiers$getPatterns() {
            return this.createSnapshot().patterns();
        }
    }

    // Does what AutocraftingNetworkComponentImplMixin does in-game
    private static class TestAutocraftingNetworkComponent extends AutocraftingNetworkComponentImpl implements NetworkTasks {
        private final Map<TaskId, Task> tasks = new HashMap<>();

        private TestAutocraftingNetworkComponent(final Network network) {
            super(() -> network.getComponent(StorageNetworkComponent.class), Executors.newSingleThreadExecutor());
        }

        @Override
        public void taskAdded(final PatternProvider provider, final Task task) {
            this.tasks.put(task.getId(), task);
            super.taskAdded(provider, task);
        }

        @Override
        public void taskRemoved(final Task task) {
            this.tasks.remove(task.getId());
            super.taskRemoved(task);
        }

        @Override
        public Map<TaskId, Task> cabletiers$getTasks() {
            return Collections.unmodifiableMap(this.tasks);
        }
    }
}
