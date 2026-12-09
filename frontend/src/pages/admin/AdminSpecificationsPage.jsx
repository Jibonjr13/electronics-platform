import { useFeedback } from '../../components/feedback/FeedbackProvider';
import CustomSelect from '../../components/ui/CustomSelect';

import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  Check,
  Edit2,
  RefreshCw,
  Save,
  Trash2,
  X,
} from 'lucide-react';

import axiosClient from '../../api/axiosClient';

const tabs = [
  { id: 'attributes', label: 'Attributes' },
  { id: 'options', label: 'Options' },
  { id: 'categories', label: 'Category Assignments' },
  { id: 'products', label: 'Product Specifications' },
];

const dataTypes = ['TEXT', 'NUMBER', 'BOOLEAN', 'OPTION'];

function getList(data) {
  if (Array.isArray(data)) return data;
  if (Array.isArray(data?.content)) return data.content;
  if (Array.isArray(data?.data)) return data.data;
  return [];
}

function getError(error) {
  return getApiErrorMessage(error, 'We could not complete that action. Please try again.');
}

function flattenCategories(categories, depth = 0, result = []) {
  for (const category of categories ?? []) {
    result.push({ ...category, depth });

    if (category.children?.length) {
      flattenCategories(category.children, depth + 1, result);
    }
  }

  return result;
}

function Field({ label, children }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm font-medium text-brand-dark">
        {label}
      </span>
      {children}
    </label>
  );
}

function TextInput(props) {
  return (
    <input
      {...props}
      value={props.value ?? ''}
      className={`w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15 ${props.className || ''}`}
    />
  );
}

function SelectInput(props) {
  return (
    <CustomSelect
      {...props}
      value={props.value ?? ''}
      className={`w-full rounded-lg border border-brand-border bg-white px-3 py-2.5 text-sm text-brand-dark outline-none focus:border-brand-orange focus:ring-2 focus:ring-brand-orange/15 ${props.className || ''}`}
    />
  );
}

function ActionButton({ children, onClick, disabled, variant = 'primary', type = 'button' }) {
  const styles = {
    primary: 'bg-brand-orange text-white hover:bg-brand-orange-dark',
    secondary: 'border border-brand-border bg-white text-brand-dark hover:bg-brand-surface',
    danger: 'border border-red-200 bg-white text-red-600 hover:bg-red-50',
  };

  return (
    <button
      type={type}
      onClick={onClick}
      disabled={disabled}
      className={`inline-flex items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-sm font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${styles[variant]}`}
    >
      {children}
    </button>
  );
}

function EmptyState({ children }) {
  return (
    <div className="rounded-lg border border-dashed border-brand-border px-5 py-10 text-center text-sm text-brand-muted">
      {children}
    </div>
  );
}

const EMPTY_ARRAY = Object.freeze([]);

function AdminSpecificationsPage() {
  const { confirm } = useFeedback();
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useState('attributes');
  const [selectedAttributeId, setSelectedAttributeId] = useState('');
  const [selectedCategoryId, setSelectedCategoryId] = useState('');
  const [selectedProductId, setSelectedProductId] = useState('');

  const [attributeForm, setAttributeForm] = useState({
    name: '',
    code: '',
    dataType: 'TEXT',
    unit: '',
    isFilterable: false,
    isComparable: false,
  });
  const [editingAttributeId, setEditingAttributeId] = useState(null);

  const [optionForm, setOptionForm] = useState({
    value: '',
    sortOrder: 0,
  });
  const [editingOptionId, setEditingOptionId] = useState(null);

  const [categoryForm, setCategoryForm] = useState({
    attributeId: '',
    isRequired: false,
    sortOrder: 0,
  });
  const [editingCategoryAssignmentId, setEditingCategoryAssignmentId] = useState(null);

  const [productForm, setProductForm] = useState({
    attributeId: '',
    textValue: '',
    numberValue: '',
    booleanValue: '',
    optionId: '',
  });
  const [editingProductSpecificationId, setEditingProductSpecificationId] = useState(null);

  const [formError, setFormError] = useState('');
  const [successMessage, setSuccessMessage] = useState('');

  const attributesQuery = useQuery({
    queryKey: ['admin-specification-attributes'],
    queryFn: async () => {
      const { data } = await axiosClient.get('/specification-attributes');
      return getList(data);
    },
  });

  const categoriesQuery = useQuery({
    queryKey: ['admin-specification-categories'],
    queryFn: async () => {
      const { data } = await axiosClient.get('/categories');
      return flattenCategories(getList(data));
    },
  });

  const productsQuery = useQuery({
    queryKey: ['admin-specification-products'],
    queryFn: async () => {
      const { data } = await axiosClient.get('/products/admin');
      return getList(data);
    },
  });

  const optionsQuery = useQuery({
    queryKey: ['admin-specification-options', selectedAttributeId],
    queryFn: async () => {
      const { data } = await axiosClient.get(
        `/specification-options/attribute/${selectedAttributeId}`,
      );
      return getList(data);
    },
    enabled: Boolean(selectedAttributeId),
  });

  const categoryAssignmentsQuery = useQuery({
    queryKey: ['admin-category-specifications', selectedCategoryId],
    queryFn: async () => {
      const { data } = await axiosClient.get(
        `/category-specifications/category/${selectedCategoryId}`,
      );
      return getList(data);
    },
    enabled: Boolean(selectedCategoryId),
  });

  const productSpecificationsQuery = useQuery({
    queryKey: ['admin-product-specifications', selectedProductId],
    queryFn: async () => {
      const { data } = await axiosClient.get(
        `/product-specifications/product/${selectedProductId}`,
      );
      return getList(data);
    },
    enabled: Boolean(selectedProductId),
  });

  const attributes = attributesQuery.data ?? EMPTY_ARRAY
  const categories = categoriesQuery.data ?? EMPTY_ARRAY
  const products = productsQuery.data ?? EMPTY_ARRAY

  const selectedAttribute = useMemo(
    () => attributes.find((item) => String(item.id) === String(selectedAttributeId)),
    [attributes, selectedAttributeId],
  );

  const activeAttributes = attributes.filter((item) => item.isActive !== false);

  const resetMessages = () => {
    setFormError('');
    setSuccessMessage('');
  };

  const refreshQueries = async (keys) => {
    await Promise.all(
      keys.map((queryKey) =>
        queryClient.invalidateQueries({ queryKey }),
      ),
    );
  };

  const attributeMutation = useMutation({
    mutationFn: async () => {
      const payload = {
        ...attributeForm,
        name: attributeForm.name.trim(),
        code: attributeForm.code.trim().toLowerCase(),
        unit: attributeForm.unit.trim() || null,
      };

      if (editingAttributeId) {
        const { data } = await axiosClient.put(
          `/specification-attributes/${editingAttributeId}`,
          payload,
        );
        return data;
      }

      const { data } = await axiosClient.post(
        '/specification-attributes',
        payload,
      );
      return data;
    },
    onSuccess: async () => {
      setAttributeForm({
        name: '',
        code: '',
        dataType: 'TEXT',
        unit: '',
        isFilterable: false,
        isComparable: false,
      });
      setEditingAttributeId(null);
      setFormError('');
      setSuccessMessage('Attribute saved successfully.');
      await refreshQueries([
        ['admin-specification-attributes'],
      ]);
    },
    onError: (error) => setFormError(getError(error)),
  });

  const deactivateAttributeMutation = useMutation({
    mutationFn: (id) =>
      axiosClient.patch(`/specification-attributes/${id}/deactivate`),
    onSuccess: async () => {
      setSuccessMessage('Attribute deactivated.');
      setFormError('');
      await refreshQueries([
        ['admin-specification-attributes'],
        ['admin-specification-options'],
        ['admin-category-specifications'],
      ]);
    },
    onError: (error) => setFormError(getError(error)),
  });

  const optionMutation = useMutation({
    mutationFn: async () => {
      const payload = {
        attributeId: Number(selectedAttributeId),
        value: optionForm.value.trim(),
        sortOrder: Number(optionForm.sortOrder),
      };

      if (editingOptionId) {
        const { data } = await axiosClient.put(
          `/specification-options/${editingOptionId}`,
          payload,
        );
        return data;
      }

      const { data } = await axiosClient.post(
        '/specification-options',
        payload,
      );
      return data;
    },
    onSuccess: async () => {
      setOptionForm({ value: '', sortOrder: 0 });
      setEditingOptionId(null);
      setFormError('');
      setSuccessMessage('Option saved successfully.');
      await refreshQueries([
        ['admin-specification-options', selectedAttributeId],
      ]);
    },
    onError: (error) => setFormError(getError(error)),
  });

  const categoryMutation = useMutation({
    mutationFn: async () => {
      const payload = {
        categoryId: Number(selectedCategoryId),
        attributeId: Number(categoryForm.attributeId),
        isRequired: categoryForm.isRequired,
        sortOrder: Number(categoryForm.sortOrder),
      };

      if (editingCategoryAssignmentId) {
        const { data } = await axiosClient.put(
          `/category-specifications/${editingCategoryAssignmentId}`,
          payload,
        );
        return data;
      }

      const { data } = await axiosClient.post(
        '/category-specifications',
        payload,
      );
      return data;
    },
    onSuccess: async () => {
      setCategoryForm({
        attributeId: '',
        isRequired: false,
        sortOrder: 0,
      });
      setEditingCategoryAssignmentId(null);
      setFormError('');
      setSuccessMessage('Category specification saved.');
      await refreshQueries([
        ['admin-category-specifications', selectedCategoryId],
      ]);
    },
    onError: (error) => setFormError(getError(error)),
  });

  const deleteCategoryAssignmentMutation = useMutation({
    mutationFn: (id) =>
      axiosClient.delete(`/category-specifications/${id}`),
    onSuccess: async () => {
      setSuccessMessage('Category assignment deleted.');
      setFormError('');
      await refreshQueries([
        ['admin-category-specifications', selectedCategoryId],
      ]);
    },
    onError: (error) => setFormError(getError(error)),
  });

  const productMutation = useMutation({
    mutationFn: async () => {
      const attribute = activeAttributes.find(
        (item) => String(item.id) === String(productForm.attributeId),
      );

      if (!attribute) {
        throw new Error('Select a valid active attribute.');
      }

      const payload = {
        productId: Number(selectedProductId),
        attributeId: Number(productForm.attributeId),
        textValue: null,
        numberValue: null,
        booleanValue: null,
        optionId: null,
      };

      if (attribute.dataType === 'TEXT') {
        payload.textValue = productForm.textValue.trim();
      } else if (attribute.dataType === 'NUMBER') {
        if (productForm.numberValue === '') {
          throw new Error('Enter a numeric value.');
        }
        payload.numberValue = Number(productForm.numberValue);
      } else if (attribute.dataType === 'BOOLEAN') {
        if (productForm.booleanValue === '') {
          throw new Error('Select true or false.');
        }
        payload.booleanValue = productForm.booleanValue === 'true';
      } else if (attribute.dataType === 'OPTION') {
        if (!productForm.optionId) {
          throw new Error('Select an option.');
        }
        payload.optionId = Number(productForm.optionId);
      } else {
        throw new Error('Unsupported attribute data type.');
      }

      if (editingProductSpecificationId) {
        const { data } = await axiosClient.put(
          `/product-specifications/${editingProductSpecificationId}`,
          payload,
        );
        return data;
      }

      const { data } = await axiosClient.post(
        '/product-specifications',
        payload,
      );
      return data;
    },
    onSuccess: async () => {
      setProductForm({
        attributeId: '',
        textValue: '',
        numberValue: '',
        booleanValue: '',
        optionId: '',
      });
      setEditingProductSpecificationId(null);
      setFormError('');
      setSuccessMessage('Product specification saved.');
      await refreshQueries([
        ['admin-product-specifications', selectedProductId],
      ]);
    },
    onError: (error) => setFormError(getError(error)),
  });

  const deleteProductSpecificationMutation = useMutation({
    mutationFn: (id) =>
      axiosClient.delete(`/product-specifications/${id}`),
    onSuccess: async () => {
      setSuccessMessage('Product specification deleted.');
      setFormError('');
      await refreshQueries([
        ['admin-product-specifications', selectedProductId],
      ]);
    },
    onError: (error) => setFormError(getError(error)),
  });

  const resetAttributeForm = () => {
    setEditingAttributeId(null);
    setAttributeForm({
      name: '',
      code: '',
      dataType: 'TEXT',
      unit: '',
      isFilterable: false,
      isComparable: false,
    });
  };

  const editAttribute = (item) => {
    resetMessages();
    setEditingAttributeId(item.id);
    setAttributeForm({
      name: item.name ?? '',
      code: item.code ?? '',
      dataType: item.dataType ?? 'TEXT',
      unit: item.unit ?? '',
      isFilterable: Boolean(item.isFilterable),
      isComparable: Boolean(item.isComparable),
    });
  };

  const editOption = (item) => {
    resetMessages();
    setEditingOptionId(item.id);
    setOptionForm({
      value: item.value ?? '',
      sortOrder: item.sortOrder ?? 0,
    });
  };

  const editCategoryAssignment = (item) => {
    resetMessages();
    setEditingCategoryAssignmentId(item.id);
    setCategoryForm({
      attributeId: String(item.attributeId),
      isRequired: Boolean(item.isRequired),
      sortOrder: item.sortOrder ?? 0,
    });
  };

  const editProductSpecification = (item) => {
    resetMessages();
    setEditingProductSpecificationId(item.id);

    setProductForm({
      attributeId: String(item.attributeId),
      textValue: item.textValue ?? '',
      numberValue: item.numberValue == null ? '' : String(item.numberValue),
      booleanValue:
        item.booleanValue == null ? '' : String(item.booleanValue),
      optionId: item.optionId == null ? '' : String(item.optionId),
    });
  };

  const selectedProductAttribute = activeAttributes.find(
    (item) => String(item.id) === String(productForm.attributeId),
  );

  const selectedProductOptionsQuery = useQuery({
    queryKey: ['admin-product-specification-options', productForm.attributeId],
    queryFn: async () => {
      const { data } = await axiosClient.get(
        `/specification-options/attribute/${productForm.attributeId}`,
      );
      return getList(data);
    },
    enabled:
      Boolean(productForm.attributeId) &&
      selectedProductAttribute?.dataType === 'OPTION',
  });

  const loading =
    attributesQuery.isLoading ||
    categoriesQuery.isLoading ||
    productsQuery.isLoading;

  if (loading) {
    return (
      <div className="space-y-4">
        <div className="h-8 w-64 animate-pulse rounded bg-brand-surface" />
        <div className="h-64 animate-pulse rounded-xl bg-white" />
      </div>
    );
  }

  if (attributesQuery.isError || categoriesQuery.isError || productsQuery.isError) {
    return (
      <div className="rounded-xl border border-red-200 bg-white p-6">
        <AlertCircle className="mb-2 text-red-500" />
        <p className="font-semibold text-brand-dark">
          Unable to load specification data.
        </p>
        <p className="mt-1 text-sm text-brand-muted">
          {getError(
            attributesQuery.error || categoriesQuery.error || productsQuery.error,
          )}
        </p>
        <ActionButton
          variant="secondary"
          onClick={() => {
            attributesQuery.refetch();
            categoriesQuery.refetch();
            productsQuery.refetch();
          }}
        >
          <RefreshCw size={15} />
          Try again
        </ActionButton>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-sm font-medium text-brand-orange">
          Catalog configuration
        </p>
        <h1 className="mt-1 text-2xl font-bold tracking-tight text-brand-dark sm:text-3xl">
          Product Specifications
        </h1>
        <p className="mt-2 text-sm text-brand-muted">
          Configure attributes, options, category requirements and product values.
        </p>
      </div>

      <div className="flex flex-wrap gap-3">
        {tabs.map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => {
              setActiveTab(tab.id);
              resetMessages();
            }}
            className={`rounded-xl border px-5 py-3 text-sm font-semibold whitespace-nowrap transition-all duration-200 cursor-pointer ${
              activeTab === tab.id
                ? 'border-brand-orange bg-brand-orange text-white shadow-sm'
                : 'border-slate-200 bg-white text-brand-dark hover:border-brand-orange hover:bg-orange-50 hover:text-brand-orange'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {formError && (
        <div className="flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
          <AlertCircle size={17} className="mt-0.5 shrink-0" />
          {formError}
        </div>
      )}

      {successMessage && (
        <div className="flex items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">
          <Check size={17} />
          {successMessage}
        </div>
      )}

      {activeTab === 'attributes' && (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,0.85fr)_minmax(0,1.15fr)]">
          <section className="h-fit rounded-xl border border-brand-border bg-white p-5">
            <h2 className="font-bold text-brand-dark">
              {editingAttributeId ? 'Edit attribute' : 'Create attribute'}
            </h2>

            <form
              className="mt-4 space-y-4"
              onSubmit={(event) => {
                event.preventDefault();
                resetMessages();
                attributeMutation.mutate();
              }}
            >
              <Field label="Attribute name">
                <TextInput id="specifications-name-1" name="specifications_name_1"
                  value={attributeForm.name ?? ''}
                  onChange={(event) =>
                    setAttributeForm((current) => ({
                      ...current,
                      name: event.target.value,
                    }))
                  }
                  maxLength={100}
                  required
                  placeholder="e.g. RAM"
                />
              </Field>

              <Field label="Attribute code">
                <TextInput id="specifications-code-2" name="specifications_code_2"
                  value={attributeForm.code ?? ''}
                  onChange={(event) =>
                    setAttributeForm((current) => ({
                      ...current,
                      code: event.target.value,
                    }))
                  }
                  maxLength={120}
                  required
                  pattern="[a-z][a-z0-9_]*"
                  placeholder="e.g. ram"
                />
                <span className="mt-1 block text-xs text-brand-muted">
                  Lowercase letters, numbers and underscores. Must start with a letter.
                </span>
              </Field>

              <Field label="Data type">
                <SelectInput id="specifications-dataType-3" name="specifications_dataType_3"
                  value={attributeForm.dataType ?? ''}
                  onChange={(event) =>
                    setAttributeForm((current) => ({
                      ...current,
                      dataType: event.target.value,
                    }))
                  }
                  disabled={Boolean(editingAttributeId)}
                >
                  {dataTypes.map((type) => (
                    <option key={type} value={type}>{type}</option>
                  ))}
                </SelectInput>
                {editingAttributeId && (
                  <span className="mt-1 block text-xs text-brand-muted">
                    Data type cannot be changed while editing.
                  </span>
                )}
              </Field>

              <Field label="Unit (optional)">
                <TextInput id="specifications-unit-4" name="specifications_unit_4"
                  value={attributeForm.unit ?? ''}
                  onChange={(event) =>
                    setAttributeForm((current) => ({
                      ...current,
                      unit: event.target.value,
                    }))
                  }
                  maxLength={30}
                  placeholder="e.g. GB"
                />
              </Field>

              <div className="space-y-3">
                <label className="flex items-center gap-2 text-sm text-brand-dark">
                  <input id="adminspecificationspage-isfilterable-1" name="adminspecificationspage_isfilterable_1"
                    type="checkbox"
                    checked={attributeForm.isFilterable ?? false}
                    onChange={(event) =>
                      setAttributeForm((current) => ({
                        ...current,
                        isFilterable: event.target.checked,
                      }))
                    }
                    className="size-4 accent-brand-orange"
                  />
                  Allow filtering
                </label>

                <label className="flex items-center gap-2 text-sm text-brand-dark">
                  <input id="adminspecificationspage-iscomparable-2" name="adminspecificationspage_iscomparable_2"
                    type="checkbox"
                    checked={attributeForm.isComparable ?? false}
                    onChange={(event) =>
                      setAttributeForm((current) => ({
                        ...current,
                        isComparable: event.target.checked,
                      }))
                    }
                    className="size-4 accent-brand-orange"
                  />
                  Allow comparison
                </label>
              </div>

              <div className="flex flex-wrap gap-2">
                <ActionButton type="submit" disabled={attributeMutation.isPending}>
                  <Save size={15} />
                  {attributeMutation.isPending
                    ? 'Saving...'
                    : editingAttributeId
                      ? 'Update attribute'
                      : 'Create attribute'}
                </ActionButton>

                {editingAttributeId && (
                  <ActionButton variant="secondary" onClick={resetAttributeForm}>
                    <X size={15} />
                    Cancel
                  </ActionButton>
                )}
              </div>
            </form>
          </section>

          <section className="rounded-xl border border-brand-border bg-white p-5">
            <div className="mb-4 flex items-center justify-between gap-3">
              <h2 className="font-bold text-brand-dark">Attributes</h2>
              <span className="text-xs text-brand-muted">
                {attributes.length} total
              </span>
            </div>

            {attributes.length ? (
              <div className="divide-y divide-brand-border">
                {attributes.map((item) => (
                  <div key={item.id} className="flex flex-col gap-3 py-4 sm:flex-row sm:items-center sm:justify-between">
                    <div className="min-w-0">
                      <div className="flex flex-wrap items-center gap-2">
                        <p className="font-semibold text-brand-dark">{item.name}</p>
                        <span className={`rounded-full px-2 py-1 text-xs font-semibold ${
                          item.isActive === false
                            ? 'bg-gray-100 text-gray-600'
                            : 'bg-emerald-50 text-emerald-700'
                        }`}>
                          {item.isActive === false ? 'Inactive' : 'Active'}
                        </span>
                      </div>
                      <p className="mt-1 text-xs text-brand-muted">
                        {item.code} · {item.dataType}{item.unit ? ` · ${item.unit}` : ''}
                      </p>
                      <p className="mt-1 text-xs text-brand-muted">
                        Filterable: {item.isFilterable ? 'Yes' : 'No'} · Comparable: {item.isComparable ? 'Yes' : 'No'}
                      </p>
                    </div>

                    <div className="flex shrink-0 gap-2">
                      <ActionButton
                        variant="secondary"
                        onClick={() => editAttribute(item)}
                      >
                        <Edit2 size={14} />
                        Edit
                      </ActionButton>
                      {item.isActive !== false && (
                        <ActionButton
                          variant="danger"
                          disabled={deactivateAttributeMutation.isPending}
                          onClick={() => {
                            confirm({
                              title: `Deactivate "${item.name}"?`,
                              message: 'This attribute will no longer be available for new specifications.',
                              confirmLabel: 'Deactivate',
                              destructive: true,
                            }).then((confirmed) => {
                              if (!confirmed) return;
                              resetMessages();
                              deactivateAttributeMutation.mutate(item.id);
                            });
                          }}
                        >
                          Deactivate
                        </ActionButton>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <EmptyState>No specification attributes found.</EmptyState>
            )}
          </section>
        </div>
      )}

      {activeTab === 'options' && (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,0.85fr)_minmax(0,1.15fr)]">
          <section className="h-fit rounded-xl border border-brand-border bg-white p-5">
            <h2 className="font-bold text-brand-dark">Manage options</h2>

            <div className="mt-4">
              <Field label="OPTION attribute">
                <SelectInput id="specifications-selectedAttributeId-5" name="specifications_selectedAttributeId_5"
                  value={selectedAttributeId ?? ''}
                  onChange={(event) => {
                    setSelectedAttributeId(event.target.value);
                    setEditingOptionId(null);
                    setOptionForm({ value: '', sortOrder: 0 });
                    resetMessages();
                  }}
                >
                  <option value="">Select attribute</option>
                  {activeAttributes
                    .filter((item) => item.dataType === 'OPTION')
                    .map((item) => (
                      <option key={item.id} value={item.id}>{item.name}</option>
                    ))}
                </SelectInput>
              </Field>
            </div>

            {selectedAttributeId && (
              <form
                className="mt-4 space-y-4"
                onSubmit={(event) => {
                  event.preventDefault();
                  resetMessages();
                  optionMutation.mutate();
                }}
              >
                <Field label="Option value">
                  <TextInput id="specifications-value-6" name="specifications_value_6"
                    value={optionForm.value ?? ''}
                    onChange={(event) =>
                      setOptionForm((current) => ({
                        ...current,
                        value: event.target.value,
                      }))
                    }
                    maxLength={150}
                    required
                    placeholder="e.g. 512GB"
                  />
                </Field>

                <Field label="Sort order">
                  <TextInput id="specifications-sortOrder-7" name="specifications_sortOrder_7"
                    type="number"
                    value={optionForm.sortOrder ?? ''}
                    onChange={(event) =>
                      setOptionForm((current) => ({
                        ...current,
                        sortOrder: event.target.value,
                      }))
                    }
                    min={0}
                    required
                  />
                </Field>

                <div className="flex flex-wrap gap-2">
                  <ActionButton type="submit" disabled={optionMutation.isPending}>
                    <Save size={15} />
                    {optionMutation.isPending
                      ? 'Saving...'
                      : editingOptionId
                        ? 'Update option'
                        : 'Create option'}
                  </ActionButton>
                  {editingOptionId && (
                    <ActionButton
                      variant="secondary"
                      onClick={() => {
                        setEditingOptionId(null);
                        setOptionForm({ value: '', sortOrder: 0 });
                      }}
                    >
                      Cancel
                    </ActionButton>
                  )}
                </div>
              </form>
            )}
          </section>

          <section className="rounded-xl border border-brand-border bg-white p-5">
            <h2 className="font-bold text-brand-dark">
              {selectedAttribute
                ? `${selectedAttribute.name} options`
                : 'Attribute options'}
            </h2>

            {!selectedAttributeId ? (
              <div className="mt-4">
                <EmptyState>Select an OPTION attribute to manage its options.</EmptyState>
              </div>
            ) : optionsQuery.isLoading ? (
              <p className="mt-4 text-sm text-brand-muted">Loading options...</p>
            ) : optionsQuery.isError ? (
              <p className="mt-4 text-sm text-red-600">{getError(optionsQuery.error)}</p>
            ) : optionsQuery.data?.length ? (
              <div className="mt-4 divide-y divide-brand-border">
                {optionsQuery.data.map((item) => (
                  <div key={item.id} className="flex items-center justify-between gap-3 py-3">
                    <div>
                      <p className="font-medium text-brand-dark">{item.value}</p>
                      <p className="text-xs text-brand-muted">
                        Sort order: {item.sortOrder}
                      </p>
                    </div>
                    <ActionButton variant="secondary" onClick={() => editOption(item)}>
                      <Edit2 size={14} />
                      Edit
                    </ActionButton>
                  </div>
                ))}
              </div>
            ) : (
              <div className="mt-4">
                <EmptyState>No options found for this attribute.</EmptyState>
              </div>
            )}
          </section>
        </div>
      )}

      {activeTab === 'categories' && (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,0.85fr)_minmax(0,1.15fr)]">
          <section className="h-fit rounded-xl border border-brand-border bg-white p-5">
            <h2 className="font-bold text-brand-dark">
              {editingCategoryAssignmentId ? 'Edit assignment' : 'Assign attribute to category'}
            </h2>

            <div className="mt-4">
              <Field label="Category">
                <SelectInput id="specifications-selectedCategoryId-8" name="specifications_selectedCategoryId_8"
                  value={selectedCategoryId ?? ''}
                  onChange={(event) => {
                    setSelectedCategoryId(event.target.value);
                    setEditingCategoryAssignmentId(null);
                    setCategoryForm({
                      attributeId: '',
                      isRequired: false,
                      sortOrder: 0,
                    });
                    resetMessages();
                  }}
                >
                  <option value="">Select category</option>
                  {categories.map((item) => (
                    <option key={item.id} value={item.id}>
                      {'— '.repeat(item.depth)}{item.name}
                    </option>
                  ))}
                </SelectInput>
              </Field>
            </div>

            {selectedCategoryId && (
              <form
                className="mt-4 space-y-4"
                onSubmit={(event) => {
                  event.preventDefault();
                  resetMessages();
                  categoryMutation.mutate();
                }}
              >
                <Field label="Attribute">
                  <SelectInput id="specifications-attributeId-9" name="specifications_attributeId_9"
                    value={categoryForm.attributeId ?? ''}
                    onChange={(event) =>
                      setCategoryForm((current) => ({
                        ...current,
                        attributeId: event.target.value,
                      }))
                    }
                    required
                  >
                    <option value="">Select attribute</option>
                    {activeAttributes.map((item) => (
                      <option key={item.id} value={item.id}>{item.name}</option>
                    ))}
                  </SelectInput>
                </Field>

                <Field label="Sort order">
                  <TextInput id="specifications-sortOrder-10" name="specifications_sortOrder_10"
                    type="number"
                    min={0}
                    value={categoryForm.sortOrder ?? ''}
                    onChange={(event) =>
                      setCategoryForm((current) => ({
                        ...current,
                        sortOrder: event.target.value,
                      }))
                    }
                    required
                  />
                </Field>

                <label className="flex items-center gap-2 text-sm text-brand-dark">
                  <input id="adminspecificationspage-isrequired-3" name="adminspecificationspage_isrequired_3"
                    type="checkbox"
                    checked={categoryForm.isRequired ?? false}
                    onChange={(event) =>
                      setCategoryForm((current) => ({
                        ...current,
                        isRequired: event.target.checked,
                      }))
                    }
                    className="size-4 accent-brand-orange"
                  />
                  Required for this category
                </label>

                <div className="flex flex-wrap gap-2">
                  <ActionButton
                    type="submit"
                    disabled={categoryMutation.isPending}
                  >
                    <Save size={15} />
                    {categoryMutation.isPending
                      ? 'Saving...'
                      : editingCategoryAssignmentId
                        ? 'Update assignment'
                        : 'Assign attribute'}
                  </ActionButton>
                  {editingCategoryAssignmentId && (
                    <ActionButton
                      variant="secondary"
                      onClick={() => {
                        setEditingCategoryAssignmentId(null);
                        setCategoryForm({
                          attributeId: '',
                          isRequired: false,
                          sortOrder: 0,
                        });
                      }}
                    >
                      Cancel
                    </ActionButton>
                  )}
                </div>
              </form>
            )}
          </section>

          <section className="rounded-xl border border-brand-border bg-white p-5">
            <h2 className="font-bold text-brand-dark">Assigned specifications</h2>

            {!selectedCategoryId ? (
              <div className="mt-4">
                <EmptyState>Select a category to view its specification assignments.</EmptyState>
              </div>
            ) : categoryAssignmentsQuery.isLoading ? (
              <p className="mt-4 text-sm text-brand-muted">Loading assignments...</p>
            ) : categoryAssignmentsQuery.isError ? (
              <p className="mt-4 text-sm text-red-600">
                {getError(categoryAssignmentsQuery.error)}
              </p>
            ) : categoryAssignmentsQuery.data?.length ? (
              <div className="mt-4 divide-y divide-brand-border">
                {categoryAssignmentsQuery.data.map((item) => (
                  <div key={item.id} className="flex flex-col gap-3 py-4 sm:flex-row sm:items-center sm:justify-between">
                    <div>
                      <p className="font-semibold text-brand-dark">{item.attributeName}</p>
                      <p className="mt-1 text-xs text-brand-muted">
                        {item.attributeCode} · {item.isRequired ? 'Required' : 'Optional'} · Order {item.sortOrder}
                      </p>
                    </div>
                    <div className="flex gap-2">
                      <ActionButton
                        variant="secondary"
                        onClick={() => editCategoryAssignment(item)}
                      >
                        <Edit2 size={14} />
                        Edit
                      </ActionButton>
                      <ActionButton
                        variant="danger"
                        disabled={deleteCategoryAssignmentMutation.isPending}
                        onClick={() => {
                          confirm({
                            title: 'Delete category assignment?',
                            message: 'This category will no longer use this specification attribute.',
                            confirmLabel: 'Delete assignment',
                            destructive: true,
                          }).then((confirmed) => {
                            if (!confirmed) return;
                            resetMessages();
                            deleteCategoryAssignmentMutation.mutate(item.id);
                          });
                        }}
                      >
                        <Trash2 size={14} />
                        Delete
                      </ActionButton>
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <div className="mt-4">
                <EmptyState>No attributes assigned to this category.</EmptyState>
              </div>
            )}
          </section>
        </div>
      )}

      {activeTab === 'products' && (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,0.85fr)_minmax(0,1.15fr)]">
          <section className="h-fit rounded-xl border border-brand-border bg-white p-5">
            <h2 className="font-bold text-brand-dark">
              {editingProductSpecificationId ? 'Edit product specification' : 'Add product specification'}
            </h2>

            <div className="mt-4">
              <Field label="Product">
                <SelectInput id="specifications-selectedProductId-11" name="specifications_selectedProductId_11"
                  value={selectedProductId ?? ''}
                  onChange={(event) => {
                    setSelectedProductId(event.target.value);
                    setEditingProductSpecificationId(null);
                    setProductForm({
                      attributeId: '',
                      textValue: '',
                      numberValue: '',
                      booleanValue: '',
                      optionId: '',
                    });
                    resetMessages();
                  }}
                >
                  <option value="">Select product</option>
                  {products.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name} {item.sku ? `(${item.sku})` : ''}
                    </option>
                  ))}
                </SelectInput>
              </Field>
            </div>

            {selectedProductId && (
              <form
                className="mt-4 space-y-4"
                onSubmit={(event) => {
                  event.preventDefault();
                  resetMessages();
                  productMutation.mutate();
                }}
              >
                <Field label="Attribute">
                  <SelectInput id="specifications-attributeId-12" name="specifications_attributeId_12"
                    value={productForm.attributeId ?? ''}
                    onChange={(event) =>
                      setProductForm({
                        attributeId: event.target.value,
                        textValue: '',
                        numberValue: '',
                        booleanValue: '',
                        optionId: '',
                      })
                    }
                    required
                    disabled={Boolean(editingProductSpecificationId)}
                  >
                    <option value="">Select attribute</option>
                    {activeAttributes.map((item) => (
                      <option key={item.id} value={item.id}>
                        {item.name} ({item.dataType})
                      </option>
                    ))}
                  </SelectInput>
                </Field>

                {selectedProductAttribute?.dataType === 'TEXT' && (
                  <Field label={`Value${selectedProductAttribute.unit ? ` (${selectedProductAttribute.unit})` : ''}`}>
                    <TextInput id="specifications-textValue-13" name="specifications_textValue_13"
                      value={productForm.textValue ?? ''}
                      onChange={(event) =>
                        setProductForm((current) => ({
                          ...current,
                          textValue: event.target.value,
                        }))
                      }
                      maxLength={1000}
                      required
                    />
                  </Field>
                )}

                {selectedProductAttribute?.dataType === 'NUMBER' && (
                  <Field label={`Numeric value${selectedProductAttribute.unit ? ` (${selectedProductAttribute.unit})` : ''}`}>
                    <TextInput id="specifications-numberValue-14" name="specifications_numberValue_14"
                      type="number"
                      step="any"
                      value={productForm.numberValue ?? ''}
                      onChange={(event) =>
                        setProductForm((current) => ({
                          ...current,
                          numberValue: event.target.value,
                        }))
                      }
                      required
                    />
                  </Field>
                )}

                {selectedProductAttribute?.dataType === 'BOOLEAN' && (
                  <Field label="Boolean value">
                    <SelectInput id="specifications-booleanValue-15" name="specifications_booleanValue_15"
                      value={productForm.booleanValue ?? ''}
                      onChange={(event) =>
                        setProductForm((current) => ({
                          ...current,
                          booleanValue: event.target.value,
                        }))
                      }
                      required
                    >
                      <option value="">Select value</option>
                      <option value="true">Yes / True</option>
                      <option value="false">No / False</option>
                    </SelectInput>
                  </Field>
                )}

                {selectedProductAttribute?.dataType === 'OPTION' && (
                  <Field label="Option">
                    <SelectInput id="specifications-optionId-16" name="specifications_optionId_16"
                      value={productForm.optionId ?? ''}
                      onChange={(event) =>
                        setProductForm((current) => ({
                          ...current,
                          optionId: event.target.value,
                        }))
                      }
                      required
                    >
                      <option value="">Select option</option>
                      {(selectedProductOptionsQuery.data ?? []).map((option) => (
                        <option key={option.id} value={option.id}>
                          {option.value}
                        </option>
                      ))}
                    </SelectInput>
                    {selectedProductOptionsQuery.isLoading && (
                      <span className="mt-1 block text-xs text-brand-muted">
                        Loading options...
                      </span>
                    )}
                  </Field>
                )}

                <div className="flex flex-wrap gap-2">
                  <ActionButton
                    type="submit"
                    disabled={
                      productMutation.isPending ||
                      !productForm.attributeId ||
                      (selectedProductAttribute?.dataType === 'OPTION' &&
                        selectedProductOptionsQuery.isLoading)
                    }
                  >
                    <Save size={15} />
                    {productMutation.isPending
                      ? 'Saving...'
                      : editingProductSpecificationId
                        ? 'Update specification'
                        : 'Add specification'}
                  </ActionButton>
                  {editingProductSpecificationId && (
                    <ActionButton
                      variant="secondary"
                      onClick={() => {
                        setEditingProductSpecificationId(null);
                        setProductForm({
                          attributeId: '',
                          textValue: '',
                          numberValue: '',
                          booleanValue: '',
                          optionId: '',
                        });
                      }}
                    >
                      Cancel
                    </ActionButton>
                  )}
                </div>
              </form>
            )}
          </section>

          <section className="rounded-xl border border-brand-border bg-white p-5">
            <h2 className="font-bold text-brand-dark">Product specifications</h2>

            {!selectedProductId ? (
              <div className="mt-4">
                <EmptyState>Select a product to view its specifications.</EmptyState>
              </div>
            ) : productSpecificationsQuery.isLoading ? (
              <p className="mt-4 text-sm text-brand-muted">Loading specifications...</p>
            ) : productSpecificationsQuery.isError ? (
              <p className="mt-4 text-sm text-red-600">
                {getError(productSpecificationsQuery.error)}
              </p>
            ) : productSpecificationsQuery.data?.length ? (
              <div className="mt-4 divide-y divide-brand-border">
                {productSpecificationsQuery.data.map((item) => {
                  const value =
                    item.textValue ??
                    item.numberValue ??
                    (item.booleanValue == null
                      ? item.optionValue
                      : item.booleanValue ? 'Yes' : 'No');

                  return (
                    <div key={item.id} className="flex flex-col gap-3 py-4 sm:flex-row sm:items-center sm:justify-between">
                      <div>
                        <p className="font-semibold text-brand-dark">{item.attributeName}</p>
                        <p className="mt-1 text-sm text-brand-muted">
                          {value ?? '—'}{item.unit ? ` ${item.unit}` : ''}
                        </p>
                      </div>
                      <div className="flex gap-2">
                        <ActionButton
                          variant="secondary"
                          onClick={() => editProductSpecification(item)}
                        >
                          <Edit2 size={14} />
                          Edit
                        </ActionButton>
                        <ActionButton
                          variant="danger"
                          disabled={deleteProductSpecificationMutation.isPending}
                          onClick={() => {
                            confirm({
                              title: `Delete ${item.attributeName} specification?`,
                              message: 'This product specification will be removed.',
                              confirmLabel: 'Delete specification',
                              destructive: true,
                            }).then((confirmed) => {
                              if (!confirmed) return;
                              resetMessages();
                              deleteProductSpecificationMutation.mutate(item.id);
                            });
                          }}
                        >
                          <Trash2 size={14} />
                          Delete
                        </ActionButton>
                      </div>
                    </div>
                  );
                })}
              </div>
            ) : (
              <div className="mt-4">
                <EmptyState>No specifications have been added to this product.</EmptyState>
              </div>
            )}
          </section>
        </div>
      )}
    </div>
  );
}

export default AdminSpecificationsPage;
